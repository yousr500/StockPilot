package com.stockpilot.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record SmtpConfig(String host, int port, String username, String password, String sender) {
    public static SmtpConfig load() {
        Properties properties=new Properties();
        Path path=Path.of("config","application-local.properties");
        if(Files.isRegularFile(path)) {
            try(InputStream input=Files.newInputStream(path)){properties.load(input);}
            catch(IOException exception){throw new DatabaseConfigurationException("Unable to read local SMTP settings.",exception);}
        }
        String host=value("STOCKPILOT_SMTP_HOST","stockpilot.smtp.host",properties);
        String portValue=value("STOCKPILOT_SMTP_PORT","stockpilot.smtp.port",properties);
        String username=value("STOCKPILOT_SMTP_USERNAME","stockpilot.smtp.username",properties);
        String password=value("STOCKPILOT_SMTP_PASSWORD","stockpilot.smtp.password",properties);
        String sender=value("STOCKPILOT_SMTP_SENDER","stockpilot.smtp.sender",properties);
        if(host==null||portValue==null||username==null||password==null||sender==null)
            throw new DatabaseConfigurationException("Password recovery email is not configured. Set the local SMTP host, port, username, app password, and sender address.");
        try {return new SmtpConfig(host,Integer.parseInt(portValue),username,password,sender);}
        catch(NumberFormatException exception){throw new DatabaseConfigurationException("The SMTP port must be a number.",exception);}
    }
    private static String value(String env,String key,Properties properties) {
        String fromEnvironment=System.getenv(env);
        if(fromEnvironment!=null&&!fromEnvironment.isBlank())return fromEnvironment.trim();
        String fromFile=properties.getProperty(key);
        return fromFile==null||fromFile.isBlank()?null:fromFile.trim();
    }
}
