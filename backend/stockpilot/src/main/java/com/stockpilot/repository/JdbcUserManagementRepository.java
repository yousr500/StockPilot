package com.stockpilot.repository;

import com.stockpilot.database.ConnectionProvider;
import com.stockpilot.model.ManagedUser;
import com.stockpilot.model.RoleProfile;

import java.sql.*;
import java.util.*;

public class JdbcUserManagementRepository implements UserManagementRepository {
    private final ConnectionProvider connections;
    public JdbcUserManagementRepository(ConnectionProvider connections){this.connections=connections;}
    @Override public List<ManagedUser> findAll()throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement s=c.prepareStatement("""
                SELECT u.id,u.username,u.first_name,u.last_name,u.email,u.active,u.approved,
                       COALESCE(GROUP_CONCAT(DISTINCT r.name ORDER BY r.name SEPARATOR ', '),'') role_names
                FROM users u LEFT JOIN user_roles ur ON ur.user_id=u.id LEFT JOIN roles r ON r.id=ur.role_id
                GROUP BY u.id ORDER BY u.approved,u.active,u.username
                """)){try(ResultSet rs=s.executeQuery()){List<ManagedUser> users=new ArrayList<>();while(rs.next()){
            String roles=rs.getString("role_names");Set<String> names=roles==null||roles.isBlank()?Set.of():Set.of(roles.split(", "));
            users.add(new ManagedUser(rs.getLong("id"),rs.getString("username"),rs.getString("first_name"),rs.getString("last_name"),rs.getString("email"),rs.getBoolean("active"),rs.getBoolean("approved"),names));
        }return users;}}
    }
    @Override public List<RoleProfile> findRoles()throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement s=c.prepareStatement("""
                SELECT r.id,r.name,r.description,p.code FROM roles r
                LEFT JOIN role_permissions rp ON rp.role_id=r.id LEFT JOIN permissions p ON p.id=rp.permission_id
                GROUP BY r.id,p.code ORDER BY r.name,p.code
                """)){try(ResultSet rs=s.executeQuery()){Map<Long,RoleAccumulator> roles=new LinkedHashMap<>();while(rs.next()){
            RoleAccumulator role=roles.computeIfAbsent(rsLong(rs,"id"),id->new RoleAccumulator(id,rsString(rs,"name"),rsString(rs,"description")));
            String code=rs.getString("code");if(code!=null)role.permissions.add(code);
        }return roles.values().stream().map(r->new RoleProfile(r.id,r.name,r.description,r.permissions)).toList();}}
    }
    private static long rsLong(ResultSet rs,String name){try{return rs.getLong(name);}catch(SQLException e){throw new IllegalStateException(e);}}
    private static String rsString(ResultSet rs,String name){try{return rs.getString(name);}catch(SQLException e){throw new IllegalStateException(e);}}
    @Override public void assignRolesAndApprove(Connection c,long userId,Set<Long> roleIds)throws SQLException{
        try(PreparedStatement check=c.prepareStatement("SELECT id FROM users WHERE id=? FOR UPDATE")){check.setLong(1,userId);try(ResultSet r=check.executeQuery()){if(!r.next())throw new SQLException("The account no longer exists.");}}
        try(PreparedStatement del=c.prepareStatement("DELETE FROM user_roles WHERE user_id=?")){del.setLong(1,userId);del.executeUpdate();}
        try(PreparedStatement add=c.prepareStatement("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE id=?")){
            for(long roleId:roleIds){add.setLong(1,userId);add.setLong(2,roleId);if(add.executeUpdate()!=1)throw new SQLException("A selected role no longer exists.");}
        }
        try(PreparedStatement update=c.prepareStatement("UPDATE users SET approved=TRUE,active=TRUE WHERE id=?")){update.setLong(1,userId);update.executeUpdate();}
    }
    @Override public void setActive(Connection c,long userId,boolean active)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("UPDATE users SET active=? WHERE id=? AND approved=TRUE")){s.setBoolean(1,active);s.setLong(2,userId);if(s.executeUpdate()!=1)throw new SQLException("Only an approved account can be activated or deactivated.");}
    }
    @Override public long countActiveAdministrators(Connection c)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("SELECT COUNT(DISTINCT u.id) FROM users u JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE r.name='ADMIN' AND u.active=TRUE AND u.approved=TRUE");ResultSet rs=s.executeQuery()){rs.next();return rs.getLong(1);}
    }
    @Override public Set<String> rolesForUser(Connection c,long userId)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("SELECT r.name FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=?")){s.setLong(1,userId);try(ResultSet rs=s.executeQuery()){Set<String> names=new HashSet<>();while(rs.next())names.add(rs.getString(1));return Set.copyOf(names);}}
    }
    private static final class RoleAccumulator{
        final long id;final String name,description;final Set<String> permissions=new TreeSet<>();
        RoleAccumulator(long id,String name,String description){this.id=id;this.name=name;this.description=description;}
    }
}
