package com.stockpilot.repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.OptionalLong;

public interface PasswordRecoveryRepository {
    boolean recordRequest(Connection connection,String emailHash,Long userId,String tokenHash,
                          LocalDateTime now,LocalDateTime expiresAt)throws SQLException;
    OptionalLong findEligibleUser(Connection connection,String username,String email)throws SQLException;
    OptionalLong findValidTokenUser(Connection connection,String username,String email,String tokenHash,
                                    LocalDateTime now)throws SQLException;
    void completeReset(Connection connection,long userId,String tokenHash,String newPasswordHash,
                       LocalDateTime now)throws SQLException;
    void invalidateToken(Connection connection,String tokenHash)throws SQLException;
}
