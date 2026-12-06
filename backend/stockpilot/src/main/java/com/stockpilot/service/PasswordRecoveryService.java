package com.stockpilot.service;

import com.stockpilot.database.ConnectionProvider;
import com.stockpilot.database.SmtpConfig;
import com.stockpilot.database.TransactionManager;
import com.stockpilot.repository.PasswordRecoveryRepository;
import com.stockpilot.security.PasswordHasher;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.function.Supplier;

public class PasswordRecoveryService {
    private static final int PASSWORD_MIN=12;
    private static final int PASSWORD_MAX=128;
    private static final String GENERIC_MESSAGE="If the account details match, a recovery code will be sent to the registered email address.";
    private final PasswordRecoveryRepository repository;
    private final ConnectionProvider connections;
    private final TransactionManager transactions;
    private final PasswordHasher hasher;
    private final Supplier<EmailSender> emailSenders;
    private final SecureRandom random=new SecureRandom();

    public PasswordRecoveryService(PasswordRecoveryRepository repository,ConnectionProvider connections,
                                   TransactionManager transactions,PasswordHasher hasher,
                                   Supplier<EmailSender> emailSenders){
        this.repository=repository;this.connections=connections;this.transactions=transactions;
        this.hasher=hasher;this.emailSenders=emailSenders;
    }
    public String requestCode(String username,String email){
        EmailSender sender=emailSenders.get();
        String normalizedEmail=email==null?"":email.trim().toLowerCase(Locale.ROOT);
        String normalizedUsername=username==null?"":username.trim();
        String emailHash=sha256(normalizedEmail);
        byte[] tokenBytes=new byte[32];random.nextBytes(tokenBytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String tokenHash=sha256(token);
        LocalDateTime now=LocalDateTime.now();
        try{
            Request result=transactions.execute(connection->{
                OptionalLong userId=OptionalLong.empty();
                if(!normalizedUsername.isBlank()&&normalizedEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
                    userId=repository.findEligibleUser(connection,normalizedUsername,normalizedEmail);
                boolean allowed=repository.recordRequest(connection,emailHash,userId.isPresent()?userId.getAsLong():null,
                        userId.isPresent()?tokenHash:null,now,userId.isPresent()?now.plusMinutes(30):null);
                return new Request(userId.isPresent()&&allowed,allowed);
            });
            if(result.sendEmail()){
                try{sender.send(normalizedEmail,"StockPilot password recovery",
                        "Your StockPilot recovery code is:\n\n"+token+"\n\nIt expires in 30 minutes and can only be used once. If you did not request this, ignore this email.");}
                catch(RuntimeException exception){invalidate(tokenHash);throw exception;}
            }
            return GENERIC_MESSAGE;
        }catch(SQLException exception){throw new DatabaseAccessException("The recovery request could not be processed. Check the database connection and try again.",exception);}
    }
    public void resetPassword(String username,String email,String token,char[] password,char[] confirmation){
        String normalizedUsername=username==null?"":username.trim();
        String normalizedEmail=email==null?"":email.trim().toLowerCase(Locale.ROOT);
        if(normalizedUsername.isBlank()||!normalizedEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
                ||token==null||token.length()<32||token.length()>64)
            throw new PasswordRecoveryException("The recovery code is invalid or expired.");
        validatePassword(password);
        if(confirmation==null||!constantTimeCharsEqual(password,confirmation))
            throw new PasswordRecoveryException("The passwords do not match.");
        String tokenHash=sha256(token.trim());
        String passwordHash=hasher.hash(password);
        LocalDateTime now=LocalDateTime.now();
        try{
            transactions.execute(connection->{
                OptionalLong userId=repository.findValidTokenUser(connection,normalizedUsername,normalizedEmail,tokenHash,now);
                if(userId.isEmpty())throw new PasswordRecoveryException("The recovery code is invalid or expired.");
                repository.completeReset(connection,userId.getAsLong(),tokenHash,passwordHash,now);
                return null;
            });
        }catch(SQLException exception){throw new DatabaseAccessException("The password could not be reset. Check the database connection and try again.",exception);}
    }
    private void invalidate(String tokenHash){try{transactions.execute(c->{repository.invalidateToken(c,tokenHash);return null;});}catch(SQLException ignored){}}
    private static void validatePassword(char[] password){if(password==null||password.length<PASSWORD_MIN||password.length>PASSWORD_MAX)throw new PasswordRecoveryException("Use a password between 12 and 128 characters.");}
    private static boolean constantTimeCharsEqual(char[] left,char[] right){
        int difference=left.length^right.length;int maximum=Math.max(left.length,right.length);
        for(int i=0;i<maximum;i++)difference|=(i<left.length?left[i]:0)^(i<right.length?right[i]:0);
        return difference==0;
    }
    private static String sha256(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException("Secure hashing is unavailable.",e);}}
    private record Request(boolean sendEmail,boolean allowed){}
}
