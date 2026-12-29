package org.jahia.modules.usercleanuptool.service;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLNonNull;

/** What happened to one entry of a deletion request. */
@GraphQLName("UserCleanupDeletionResult")
@GraphQLDescription("What happened to one entry of a deletion request")
public final class DeletionResult {

    /** The names are stable: the administration page translates them. */
    @GraphQLName("UserCleanupDeletionStatus")
    @GraphQLDescription("The outcome of the deletion of one entry")
    public enum Status {
        /** The entry is deleted. */
        DELETED,
        /** No node has this identifier, or it is already deleted. */
        NOT_FOUND,
        /** The node is neither an access control entry nor a group member. */
        WRONG_TYPE,
        /** The user or group of the entry exists, or it cannot be checked. */
        NOT_ORPHAN,
        /** An external provider is not available, so nothing proves that the user is missing. */
        PROVIDER_UNAVAILABLE,
        /** The repository failed. The log of the server gives the reason. */
        FAILED
    }

    private final String id;
    private final String path;
    private final Status status;

    public DeletionResult(String id, String path, Status status) {
        this.id = id;
        this.path = path;
        this.status = status;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("id")
    @GraphQLDescription("The identifier of the request")
    public String getId() {
        return id;
    }

    /** The path of the node, or null when it was not found. */
    @GraphQLField
    @GraphQLName("path")
    @GraphQLDescription("Path of the node, or null when it was not found")
    public String getPath() {
        return path;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("status")
    @GraphQLDescription("The outcome")
    public Status getStatus() {
        return status;
    }
}
