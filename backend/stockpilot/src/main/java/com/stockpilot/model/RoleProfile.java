package com.stockpilot.model;

import java.util.Set;

public record RoleProfile(long id,String name,String description,Set<String> permissionCodes){
    public RoleProfile{permissionCodes=Set.copyOf(permissionCodes);}
}
