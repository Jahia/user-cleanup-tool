package org.jahia.modules.usercleanuptool.graphql;

import java.util.List;
import java.util.function.Supplier;

import org.jahia.modules.graphql.provider.dxm.security.GraphQLRequiresPermission;
import org.jahia.modules.usercleanuptool.graphql.UserCleanupGqlException.Code;
import org.jahia.modules.usercleanuptool.service.DeletionResult;
import org.jahia.modules.usercleanuptool.service.UserCleanupService;
import org.jahia.services.usermanager.JahiaUser;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLNonNull;

@GraphQLName("UserCleanupMutation")
@GraphQLDescription("User cleanup mutations")
public class UserCleanupMutation {

    static final int MAX_ENTRIES = 100;

    private final UserCleanupService service;
    private final Supplier<JahiaUser> currentUser;

    UserCleanupMutation(UserCleanupService service, Supplier<JahiaUser> currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GraphQLField
    @GraphQLNonNull
    @GraphQLName("deleteOrphans")
    @GraphQLDescription("Deletes the given entries. The server checks each one again, and refuses it when its user or group exists or when it is another type of node. Returns one result for each entry.")
    @GraphQLRequiresPermission(UserCleanupQuery.PERMISSION)
    public List<DeletionResult> deleteOrphans(
            @GraphQLName("ids") @GraphQLNonNull @GraphQLDescription("Identifiers of the entries to delete, 100 at most") List<@GraphQLNonNull String> ids) {
        if (ids == null || ids.isEmpty() || ids.size() > MAX_ENTRIES || !ids.stream().allMatch(UserCleanupMutation::isIdentifier)) {
            throw new UserCleanupGqlException(Code.INVALID_SELECTION);
        }
        final JahiaUser user = currentUser.get();
        return service.delete(ids, user != null ? user.getUserKey() : "unknown");
    }

    /** An identifier can be another value than a UUID in an external provider, but it has no control character. */
    private static boolean isIdentifier(String id) {
        return id != null && !id.isEmpty() && id.chars().noneMatch(Character::isISOControl);
    }
}
