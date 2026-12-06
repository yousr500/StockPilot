package com.stockpilot.service;

import com.stockpilot.database.TransactionManager;
import com.stockpilot.model.AuthenticatedUser;
import com.stockpilot.model.ManagedUser;
import com.stockpilot.model.RoleProfile;
import com.stockpilot.repository.UserManagementRepository;
import com.stockpilot.security.PermissionService;
import com.stockpilot.security.SessionContext;
import com.stockpilot.security.AccessDeniedException;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class UserManagementService {
    private final UserManagementRepository repository;private final TransactionManager transactions;
    private final SessionContext session;private final PermissionService permissions=new PermissionService();
    public UserManagementService(UserManagementRepository repository,TransactionManager transactions,SessionContext session){this.repository=repository;this.transactions=transactions;this.session=session;}
    public List<ManagedUser> users(){require("USER_VIEW");try{return repository.findAll();}catch(SQLException e){throw new DatabaseAccessException("The user list could not be loaded.",e);}}
    public List<RoleProfile> roles(){require("ROLE_MANAGE");try{return repository.findRoles();}catch(SQLException e){throw new DatabaseAccessException("The available roles could not be loaded.",e);}}
    public void assignRoles(long userId,Set<Long> roleIds){
        require("ROLE_MANAGE");if(roleIds==null||roleIds.isEmpty())throw new ReferenceDataException("Assign at least one role before approving this account.");
        Set<Long> known=roles().stream().map(RoleProfile::id).collect(Collectors.toSet());if(!known.containsAll(roleIds))throw new ReferenceDataException("Choose only roles defined in StockPilot.");
        AuthenticatedUser actor=session.currentUser().orElseThrow();
        try{transactions.execute(c->{
            Set<String> current=repository.rolesForUser(c,userId);
            boolean removingAdmin=current.contains("ADMIN")&&roles().stream().filter(r->roleIds.contains(r.id())).noneMatch(r->r.name().equals("ADMIN"));
            if(actor.id()==userId&&removingAdmin)throw new AccessDeniedException("You cannot remove your own administrator role.");
            if(removingAdmin&&repository.countActiveAdministrators(c)<=1)throw new ReferenceDataException("StockPilot must retain at least one active administrator.");
            repository.assignRolesAndApprove(c,userId,roleIds);return null;
        });}catch(SQLException e){throw new DatabaseAccessException("Roles could not be assigned to this account.",e);}
    }
    public void setActive(long userId,boolean active){
        require("USER_MANAGE");AuthenticatedUser actor=session.currentUser().orElseThrow();
        if(actor.id()==userId&&!active)throw new AccessDeniedException("You cannot deactivate your own account.");
        try{transactions.execute(c->{
            Set<String> roles=repository.rolesForUser(c,userId);
            if(!active&&roles.contains("ADMIN")&&repository.countActiveAdministrators(c)<=1)throw new ReferenceDataException("StockPilot must retain at least one active administrator.");
            repository.setActive(c,userId,active);return null;
        });}catch(SQLException e){throw new DatabaseAccessException("The account status could not be updated.",e);}
    }
    private void require(String code){permissions.requirePermission(session.currentUser().orElse(null),code);}
}
