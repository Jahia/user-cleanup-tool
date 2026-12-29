package org.jahia.modules.usercleanuptool.service;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLNonNull;

/** A provider of users or groups that are stored outside Jahia, such as an LDAP directory. */
@GraphQLName("UserCleanupProvider")
@GraphQLDescription("A provider of users or groups that are stored outside Jahia, such as an LDAP directory")
public final class ExternalProvider {

    /** What the provider gives. */
    @GraphQLName("UserCleanupProviderType")
    @GraphQLDescription("What an external provider gives")
    public enum Type { USER, GROUP }

    private final Type type;
    private final String key;
    private final String mountPoint;
    private final boolean available;

    public ExternalProvider(Type type, String key, String mountPoint, boolean available) {
        this.type = type;
        this.key = key;
        this.mountPoint = mountPoint;
        this.available = available;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("type")
    @GraphQLDescription("Whether it gives users or groups")
    public Type getType() {
        return type;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("key")
    @GraphQLDescription("Key of the provider")
    public String getKey() {
        return key;
    }

    @GraphQLField
    @GraphQLName("mountPoint")
    @GraphQLDescription("Path under which its users or groups appear in the repository")
    public String getMountPoint() {
        return mountPoint;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("isAvailable")
    @GraphQLDescription("Whether the provider answers")
    public boolean isAvailable() {
        return available;
    }
}
