package com.stockpilot.database;

import com.stockpilot.repository.JdbcPasswordRecoveryRepository;
import com.stockpilot.repository.JdbcUserRepository;
import com.stockpilot.repository.UserRepository;
import com.stockpilot.security.PasswordHasher;
import com.stockpilot.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="stockpilot.db.integration",matches="true")
class PasswordRecoveryIntegrationTest {
    private ConnectionProvider connections;private TransactionManager transactions;private PasswordHasher hasher;
    private AuthenticationService authentication;private PasswordRecoveryService recovery;private CapturingSender sender;
    private String username,email;private long userId;

    @BeforeEach void setUp()throws Exception{
        DatabaseConfig config=DatabaseConfig.load();connections=new DriverManagerConnectionProvider(config);transactions=new TransactionManager(connections);
        DatabaseInitializer initializer=new DatabaseInitializer(connections,transactions);initializer.initialize();
        hasher=new PasswordHasher();JdbcUserRepository users=new JdbcUserRepository(connections);
        authentication=new AuthenticationService(initializer,users,transactions,hasher);
        String suffix=UUID.randomUUID().toString().replace("-", "").substring(0,10);username="recover-"+suffix;email="recover-"+suffix+"@example.invalid";
        userId=transactions.execute(c->users.createAdministrator(c,new UserRepository.AdministratorRegistration(username,"Recovery","Tester",email),hasher.hash("original-admin-password-88".toCharArray())));
        sender=new CapturingSender();recovery=new PasswordRecoveryService(new JdbcPasswordRecoveryRepository(),connections,transactions,hasher,()->sender);
    }
    @Test void resetCodeIsGenericSingleUseAndRateLimited()throws Exception{
        try{
            String response=recovery.requestCode(username,email);assertTrue(response.startsWith("If the account details match"));assertEquals(1,sender.messages.size());
            String code=sender.messages.getFirst();
            assertTrue(recovery.requestCode("unknown",email).startsWith("If the account details match"));assertEquals(1,sender.messages.size());
            assertThrows(PasswordRecoveryException.class,()->recovery.resetPassword(username,email,"bad-code-which-is-long-enough-to-be-considered-a-code", "new-admin-password-99".toCharArray(),"new-admin-password-99".toCharArray()));
            recovery.resetPassword(username,email,code,"new-admin-password-99".toCharArray(),"new-admin-password-99".toCharArray());
            assertEquals(username,authentication.authenticate(username,"new-admin-password-99".toCharArray()).username());
            assertThrows(PasswordRecoveryException.class,()->recovery.resetPassword(username,email,code,"new-admin-password-99".toCharArray(),"new-admin-password-99".toCharArray()));
            recovery.requestCode(username,email);recovery.requestCode(username,email);recovery.requestCode(username,email);
            assertEquals(2,sender.messages.size(), "Only requests within the email rate limit should send a code");
        }finally{cleanup();}
    }
    @Test void localRecoveryResetsOnlyTheMatchingActiveAdministrator()throws Exception{
        char[] replacement="replacement-admin-password-44".toCharArray();
        try{
            authentication.resetAdministratorPasswordLocally(username,replacement,replacement.clone());
            assertEquals(username,authentication.authenticate(username,replacement).username());
            assertThrows(AuthenticationException.class,()->authentication.authenticate(username,"original-admin-password-88".toCharArray()));
            assertThrows(AdministratorSetupException.class,()->authentication.resetAdministratorPasswordLocally(
                    "missing-"+username,replacement,replacement.clone()));
        }finally{cleanup();java.util.Arrays.fill(replacement,'\0');}
    }
    private void cleanup()throws Exception{
        String emailHash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(email.toLowerCase().getBytes(StandardCharsets.UTF_8)));
        try(Connection c=connections.getConnection()){
            try(PreparedStatement p=c.prepareStatement("DELETE FROM password_reset_tokens WHERE email_hash=?")){p.setString(1,emailHash);p.executeUpdate();}
            try(PreparedStatement p=c.prepareStatement("DELETE FROM password_reset_rate_limits WHERE email_hash=?")){p.setString(1,emailHash);p.executeUpdate();}
            try(PreparedStatement p=c.prepareStatement("DELETE FROM user_roles WHERE user_id=?")){p.setLong(1,userId);p.executeUpdate();}
            try(PreparedStatement p=c.prepareStatement("DELETE FROM users WHERE id=?")){p.setLong(1,userId);p.executeUpdate();}
        }
    }
    private static final class CapturingSender implements EmailSender{
        final List<String> messages=new ArrayList<>();
        @Override public void send(String recipient,String subject,String body){Matcher m=Pattern.compile("(?m)^([A-Za-z0-9_-]{40,})$").matcher(body);if(!m.find())throw new AssertionError("A recovery code was not included in the email.");messages.add(m.group(1));}
    }
}
