package com.stockpilot.repository;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.OptionalLong;

public class JdbcPasswordRecoveryRepository implements PasswordRecoveryRepository {
    @Override public OptionalLong findEligibleUser(Connection c,String username,String email)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("SELECT id FROM users WHERE username=? AND LOWER(email)=LOWER(?) AND active=TRUE AND approved=TRUE")){
            s.setString(1,username);s.setString(2,email);try(ResultSet r=s.executeQuery()){return r.next()?OptionalLong.of(r.getLong(1)):OptionalLong.empty();}
        }
    }
    @Override public boolean recordRequest(Connection c,String emailHash,Long userId,String tokenHash,
                                           LocalDateTime now,LocalDateTime expiresAt)throws SQLException {
        try(PreparedStatement insert=c.prepareStatement("INSERT IGNORE INTO password_reset_rate_limits(email_hash,window_started_at,request_count) VALUES(?,?,0)")){
            insert.setString(1,emailHash);insert.setTimestamp(2,Timestamp.valueOf(now));insert.executeUpdate();
        }
        LocalDateTime window;int count;
        try(PreparedStatement select=c.prepareStatement("SELECT window_started_at,request_count FROM password_reset_rate_limits WHERE email_hash=? FOR UPDATE")){
            select.setString(1,emailHash);try(ResultSet rs=select.executeQuery()){rs.next();window=rs.getTimestamp(1).toLocalDateTime();count=rs.getInt(2);}
        }
        if(!window.isAfter(now.minusHours(1))){window=now;count=0;}
        if(count>=3){
            try(PreparedStatement update=c.prepareStatement("UPDATE password_reset_rate_limits SET window_started_at=?,request_count=? WHERE email_hash=?")){
                update.setTimestamp(1,Timestamp.valueOf(window));update.setInt(2,count);update.setString(3,emailHash);update.executeUpdate();
            }
            return false;
        }
        try(PreparedStatement update=c.prepareStatement("UPDATE password_reset_rate_limits SET window_started_at=?,request_count=? WHERE email_hash=?")){
            update.setTimestamp(1,Timestamp.valueOf(window));update.setInt(2,count+1);update.setString(3,emailHash);update.executeUpdate();
        }
        if(userId!=null){
            try(PreparedStatement invalidate=c.prepareStatement("UPDATE password_reset_tokens SET used_at=? WHERE user_id=? AND used_at IS NULL")){
                invalidate.setTimestamp(1,Timestamp.valueOf(now));invalidate.setLong(2,userId);invalidate.executeUpdate();
            }
        }
        try(PreparedStatement insert=c.prepareStatement("INSERT INTO password_reset_tokens(user_id,email_hash,token_hash,created_at,expires_at) VALUES(?,?,?,?,?)")){
            if(userId==null)insert.setNull(1,Types.BIGINT);else insert.setLong(1,userId);
            insert.setString(2,emailHash);if(tokenHash==null)insert.setNull(3,Types.CHAR);else insert.setString(3,tokenHash);
            insert.setTimestamp(4,Timestamp.valueOf(now));if(expiresAt==null)insert.setNull(5,Types.TIMESTAMP);else insert.setTimestamp(5,Timestamp.valueOf(expiresAt));insert.executeUpdate();
        }
        return true;
    }
    @Override public OptionalLong findValidTokenUser(Connection c,String username,String email,String tokenHash,LocalDateTime now)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("""
                SELECT t.id,t.user_id FROM password_reset_tokens t JOIN users u ON u.id=t.user_id
                WHERE u.username=? AND LOWER(u.email)=LOWER(?) AND u.active=TRUE AND u.approved=TRUE
                  AND t.token_hash=? AND t.used_at IS NULL AND t.expires_at>?
                ORDER BY t.created_at DESC LIMIT 1 FOR UPDATE
                """)){
            s.setString(1,username);s.setString(2,email);s.setString(3,tokenHash);s.setTimestamp(4,Timestamp.valueOf(now));
            try(ResultSet r=s.executeQuery()){return r.next()?OptionalLong.of(r.getLong("user_id")):OptionalLong.empty();}
        }
    }
    @Override public void completeReset(Connection c,long userId,String tokenHash,String newHash,LocalDateTime now)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("UPDATE users SET password_hash=? WHERE id=? AND active=TRUE AND approved=TRUE")){
            s.setString(1,newHash);s.setLong(2,userId);if(s.executeUpdate()!=1)throw new SQLException("The account is unavailable.");
        }
        try(PreparedStatement s=c.prepareStatement("UPDATE password_reset_tokens SET used_at=? WHERE user_id=? AND token_hash=? AND used_at IS NULL")){
            s.setTimestamp(1,Timestamp.valueOf(now));s.setLong(2,userId);s.setString(3,tokenHash);if(s.executeUpdate()!=1)throw new SQLException("The recovery code was already used.");
        }
    }
    @Override public void invalidateToken(Connection c,String tokenHash)throws SQLException{
        try(PreparedStatement s=c.prepareStatement("UPDATE password_reset_tokens SET used_at=CURRENT_TIMESTAMP WHERE token_hash=? AND used_at IS NULL")){s.setString(1,tokenHash);s.executeUpdate();}
    }
}
