package com.stockpilot.model;

import java.util.Set;

public record ManagedUser(long id,String username,String firstName,String lastName,String email,
                          boolean active,boolean approved,Set<String> roleNames){
    public ManagedUser{roleNames=Set.copyOf(roleNames);}
    public String fullName(){return (firstName+" "+lastName).trim();}
    public String status(){return !approved?"Pending role assignment":active?"Active":"Deactivated";}
}
