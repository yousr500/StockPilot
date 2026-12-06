package com.stockpilot.database;

import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.model.RoleProfile;
import com.stockpilot.repository.JdbcUserManagementRepository;
import com.stockpilot.repository.JdbcUserRepository;
import com.stockpilot.repository.UserRepository;
import com.stockpilot.security.PasswordHasher;
import com.stockpilot.security.SessionContext;
import com.stockpilot.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="stockpilot.db.integration",matches="true")
class UserManagementIntegrationTest {
    private ConnectionProvider connections;private TransactionManager transactions;private AuthenticationService authentication;
    private UserManagementService userManagement;private SessionContext adminSession;

    @BeforeEach void setUp()throws Exception{
        DatabaseConfig config=DatabaseConfig.load();connections=new DriverManagerConnectionProvider(config);transactions=new TransactionManager(connections);
        DatabaseInitializer initializer=new DatabaseInitializer(connections,transactions);initializer.initialize();
        authentication=new AuthenticationService(initializer,new JdbcUserRepository(connections),transactions,new PasswordHasher());
        adminSession=new SessionContext();adminSession.signIn(new AuthenticatedUser(Long.MAX_VALUE,"test-admin","Test","Admin",Set.of("ADMIN"),Set.of("USER_VIEW","USER_MANAGE","ROLE_MANAGE")));
        userManagement=new UserManagementService(new JdbcUserManagementRepository(connections),transactions,adminSession);
    }
    @Test void registeredUsersWaitForAdminRoleAssignmentAndReceiveOnlyThatActorPermissionSet()throws Exception{
        String suffix=UUID.randomUUID().toString().replace("-", "").substring(0,10);String username="actor-"+suffix,email="actor-"+suffix+"@example.invalid";
        char[] password="temporary-actor-password-28".toCharArray();long userId=0;
        try{
            authentication.register(username,"Test","Actor",email,password);
            assertThrows(AccountPendingException.class,()->authentication.authenticate(username,password));
            RoleProfile sales=userManagement.roles().stream().filter(r->r.name().equals("SALES_EMPLOYEE")).findFirst().orElseThrow();
            assertTrue(sales.permissionCodes().contains("SALE_CREATE"));
            assertFalse(sales.permissionCodes().contains("USER_MANAGE"));
            assertFalse(userManagement.roles().stream().filter(r->r.name().equals("MANAGER")).findFirst().orElseThrow().permissionCodes().contains("USER_VIEW"));
            userId=userManagement.users().stream().filter(u->u.username().equals(username)).findFirst().orElseThrow().id();
            userManagement.assignRoles(userId,Set.of(sales.id()));
            var signedIn=authentication.authenticate(username,password);
            assertTrue(signedIn.roleNames().contains("SALES_EMPLOYEE"));
            assertTrue(signedIn.permissionCodes().contains("SALE_CREATE"));
            assertFalse(signedIn.permissionCodes().contains("USER_MANAGE"));
            userManagement.setActive(userId,false);
            assertThrows(AuthenticationException.class,()->authentication.authenticate(username,password));
        }finally{
            long cleanupId=userId;
            try(Connection c=connections.getConnection()){
                if(cleanupId!=0){try(PreparedStatement tokens=c.prepareStatement("DELETE FROM password_reset_tokens WHERE user_id=?")){tokens.setLong(1,cleanupId);tokens.executeUpdate();}
                    try(PreparedStatement roles=c.prepareStatement("DELETE FROM user_roles WHERE user_id=?")){roles.setLong(1,cleanupId);roles.executeUpdate();}
                    try(PreparedStatement user=c.prepareStatement("DELETE FROM users WHERE id=?")){user.setLong(1,cleanupId);user.executeUpdate();}}
            }
            java.util.Arrays.fill(password,'\0');
        }
    }
}
