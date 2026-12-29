package org.jahia.modules.usercleanuptool.graphql;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.Test;

import graphql.annotations.AnnotationsSchemaCreator;
import graphql.schema.GraphQLObjectType;
import graphql.schema.GraphQLSchema;
import graphql.schema.GraphQLTypeUtil;

/** Builds the types of the API, as an error in one of them stops the whole GraphQL API of Jahia. */
public class UserCleanupSchemaTest {

    private final GraphQLSchema schema = AnnotationsSchemaCreator.newAnnotationsSchema()
            .query(UserCleanupQuery.class)
            .mutation(UserCleanupMutation.class)
            .build();

    private static String fields(GraphQLObjectType type) {
        return type.getFieldDefinitions().stream()
                .map(field -> field.getName() + field.getArguments().stream()
                        .map(argument -> argument.getName() + ": " + GraphQLTypeUtil.simplePrint(argument.getType()))
                        .collect(Collectors.joining(", ", "(", ")")) + ": " + GraphQLTypeUtil.simplePrint(field.getType()))
                .sorted()
                .collect(Collectors.joining("\n"));
    }

    @Test
    public void exposesTheDocumentedFields() {
        assertEquals(String.join("\n", Arrays.asList(
                "orphans(kind: UserCleanupEntryKind!, offset: Int, limit: Int): UserCleanupPage",
                "providers(): [UserCleanupProvider]")), fields(schema.getQueryType()));
        assertEquals("deleteOrphans(ids: [String!]!): [UserCleanupDeletionResult]!", fields(schema.getMutationType()));
        assertEquals("id(): String!\npath(): String\nstatus(): UserCleanupDeletionStatus!",
                fields(schema.getObjectType("UserCleanupDeletionResult")));
        assertEquals("entries(): [UserCleanupEntry]!\nhasMore(): Boolean!", fields(schema.getObjectType("UserCleanupPage")));
        assertEquals("id(): String!\nname(): String!\nnodeType(): String!\npath(): String!\nreference(): String",
                fields(schema.getObjectType("UserCleanupEntry")));
        assertEquals("isAvailable(): Boolean!\nkey(): String!\nmountPoint(): String\nstate(): UserCleanupProviderState!\ntype(): UserCleanupProviderType!",
                fields(schema.getObjectType("UserCleanupProvider")));
    }
}
