package org.jahia.modules.usercleanuptool.service;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLNonNull;

/** A node that refers to a user or group that no longer exists. */
@GraphQLName("UserCleanupEntry")
@GraphQLDescription("A node that refers to a user or group that no longer exists")
public final class OrphanEntry {

    private final String id;
    private final String name;
    private final String path;
    private final String nodeType;
    private final String reference;

    public OrphanEntry(String id, String name, String path, String nodeType, String reference) {
        this.id = id;
        this.name = name;
        this.path = path;
        this.nodeType = nodeType;
        this.reference = reference;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("id")
    @GraphQLDescription("Identifier of the node, to give to the deletion")
    public String getId() {
        return id;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("name")
    @GraphQLDescription("Name of the node")
    public String getName() {
        return name;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("path")
    @GraphQLDescription("Path of the node")
    public String getPath() {
        return path;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("nodeType")
    @GraphQLDescription("Primary type of the node")
    public String getNodeType() {
        return nodeType;
    }

    @GraphQLField
    @GraphQLName("reference")
    @GraphQLDescription("The missing principal of an access control entry, such as u:bob, or the identifier that a group member refers to")
    public String getReference() {
        return reference;
    }
}
