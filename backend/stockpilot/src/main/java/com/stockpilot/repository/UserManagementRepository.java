package com.stockpilot.repository;

import com.stockpilot.model.ManagedUser;
import com.stockpilot.model.RoleProfile;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

public interface UserManagementRepository {
    List<ManagedUser> findAll()throws SQLException;
    List<RoleProfile> findRoles()throws SQLException;
    void assignRolesAndApprove(Connection connection,long userId,Set<Long> roleIds)throws SQLException;
    void setActive(Connection connection,long userId,boolean active)throws SQLException;
    long countActiveAdministrators(Connection connection)throws SQLException;
    Set<String> rolesForUser(Connection connection,long userId)throws SQLException;
}
