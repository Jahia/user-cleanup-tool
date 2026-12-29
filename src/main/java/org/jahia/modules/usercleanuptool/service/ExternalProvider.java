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
    public enum Type {
        /** Users. */
        USER,
        /** Groups. */
        GROUP,
        /** Users, groups or both: this is not known while the provider is not running. */
        USER_OR_GROUP
    }

    /** Whether the provider answers, or why its users and groups cannot be told from missing ones. */
    @GraphQLName("UserCleanupProviderState")
    @GraphQLDescription("Whether an external provider answers, or why its users and groups cannot be told from missing ones")
    public enum State {
        /** It answers, and gives at least one user or group. */
        AVAILABLE,
        /** It is registered but not mounted, for example after its directory stopped answering. */
        NOT_MOUNTED,
        /** It is mounted but does not answer. */
        NOT_AVAILABLE,
        /** It gives no user or no group at all, as it does when an error is hidden. */
        NO_ENTRY,
        /** The key is an LDAP configuration without provider, as when the LDAP module is stopped. */
        CONFIGURATION_WITHOUT_PROVIDER,
        /** The key is a stopped module, and a provider that this server used is not running. */
        MODULE_STOPPED
    }

    private final Type type;
    private final String key;
    private final String mountPoint;
    private final State state;

    public ExternalProvider(Type type, String key, String mountPoint, State state) {
        this.type = type;
        this.key = key;
        this.mountPoint = mountPoint;
        this.state = state;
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
    @GraphQLDescription("Key of the provider, or the name of the configuration or module that has no running provider")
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
    @GraphQLDescription("Whether the provider answers, and gives at least one user or group")
    public boolean isAvailable() {
        return state == State.AVAILABLE;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("state")
    @GraphQLDescription("The state of the provider, checked now")
    public State getState() {
        return state;
    }
}
