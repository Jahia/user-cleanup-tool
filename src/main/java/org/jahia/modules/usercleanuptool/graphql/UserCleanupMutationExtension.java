package org.jahia.modules.usercleanuptool.graphql;

import org.jahia.modules.graphql.provider.dxm.DXGraphQLProvider;
import org.jahia.modules.usercleanuptool.service.UserCleanupService;
import org.jahia.services.content.JCRSessionFactory;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLTypeExtension;

@GraphQLTypeExtension(DXGraphQLProvider.Mutation.class)
@GraphQLDescription("User cleanup mutations")
public class UserCleanupMutationExtension {

    private UserCleanupMutationExtension() {
    }

    @GraphQLField
    @GraphQLName("userCleanup")
    @GraphQLDescription("User cleanup mutation namespace")
    public static UserCleanupMutation userCleanup() {
        return new UserCleanupMutation(UserCleanupService.create(), () -> JCRSessionFactory.getInstance().getCurrentUser());
    }
}
