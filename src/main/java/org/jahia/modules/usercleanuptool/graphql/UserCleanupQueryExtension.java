package org.jahia.modules.usercleanuptool.graphql;

import org.jahia.modules.graphql.provider.dxm.DXGraphQLProvider;
import org.jahia.modules.usercleanuptool.service.UserCleanupService;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLTypeExtension;

@GraphQLTypeExtension(DXGraphQLProvider.Query.class)
@GraphQLDescription("User cleanup queries")
public class UserCleanupQueryExtension {

    private UserCleanupQueryExtension() {
    }

    @GraphQLField
    @GraphQLName("userCleanup")
    @GraphQLDescription("User cleanup query namespace")
    public static UserCleanupQuery userCleanup() {
        return new UserCleanupQuery(UserCleanupService.create());
    }
}
