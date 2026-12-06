package com.stockpilot.app;

import com.stockpilot.database.*;
import com.stockpilot.repository.JdbcUserRepository;
import com.stockpilot.security.PasswordHasher;
import com.stockpilot.service.AuthenticationService;

import java.io.Console;
import java.sql.DriverManager;
import java.util.Arrays;

public final class ResetAdministratorPassword {
    private ResetAdministratorPassword(){}
    public static void main(String[] args){
        Console console=System.console();
        if(console==null){System.err.println("Run this recovery command from an external PowerShell or Windows Terminal window so the new password can be entered without echo.");return;}
        char[] password=null,confirmation=null;
        try{
            DatabaseConfig config=DatabaseConfig.load();
            ConnectionProvider connections=()->DriverManager.getConnection(config.url(),config.username(),config.password());
            TransactionManager transactions=new TransactionManager(connections);
            JdbcUserRepository users=new JdbcUserRepository(connections);
            AuthenticationService authentication=new AuthenticationService(new DatabaseInitializer(connections,transactions),users,transactions,new PasswordHasher());
            if(authentication.initialize())throw new IllegalStateException("No administrator exists yet. Launch StockPilot normally to create the first administrator.");
            String username=console.readLine("Administrator username: ");
            password=console.readPassword("New password (12 to 128 characters): ");
            confirmation=console.readPassword("Confirm new password: ");
            authentication.resetAdministratorPasswordLocally(username,password,confirmation);
            console.printf("The administrator password was reset. Sign in to StockPilot with the new password.%n");
        }catch(RuntimeException exception){console.printf("Password reset failed: %s%n",exception.getMessage());}
        finally{if(password!=null)Arrays.fill(password,'\0');if(confirmation!=null)Arrays.fill(confirmation,'\0');}
    }
}
