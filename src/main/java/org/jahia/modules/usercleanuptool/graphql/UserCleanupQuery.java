package org.jahia.modules.usercleanuptool.graphql;

import java.util.List;

import javax.jcr.RepositoryException;

import org.jahia.modules.graphql.provider.dxm.security.GraphQLRequiresPermission;
import org.jahia.modules.usercleanuptool.graphql.UserCleanupGqlException.Code;
import org.jahia.modules.usercleanuptool.service.EntryKind;
import org.jahia.modules.usercleanuptool.service.ExternalProvider;
import org.jahia.modules.usercleanuptool.service.OrphanPage;
import org.jahia.modules.usercleanuptool.service.ProviderUnavailableException;
import org.jahia.modules.usercleanuptool.service.UserCleanupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import graphql.annotations.annotationTypes.GraphQLDescription;
import graphql.annotations.annotationTypes.GraphQLField;
import graphql.annotations.annotationTypes.GraphQLName;
import graphql.annotations.annotationTypes.GraphQLNonNull;

@GraphQLName("UserCleanupQuery")
@GraphQLDescription("User cleanup queries")
public class UserCleanupQuery {

    /** The permission of the server administrators, required by the administration page and by every field of the API. */
    static final String PERMISSION = "admin";
    static final int DEFAULT_LIMIT = 25;
    static final int MAX_LIMIT = 100;

    private static final Logger logger = LoggerFactory.getLogger(UserCleanupQuery.class);

    private final UserCleanupService service;

    UserCleanupQuery(UserCleanupService service) {
        this.service = service;
    }

    @GraphQLField
    @GraphQLName("providers")
    @GraphQLDescription("The external user and group providers, checked now, with each LDAP configuration and each stopped module that lacks its provider. A provider whose module was uninstalled can be absent, and its users then look missing.")
    @GraphQLRequiresPermission(PERMISSION)
    public List<ExternalProvider> getProviders() {
        try {
            return service.getProviders();
        } catch (RepositoryException | IllegalStateException e) {
            logger.error("Cannot read the external providers", e);
            throw new UserCleanupGqlException(Code.READ_FAILED);
        }
    }

    @GraphQLField
    @GraphQLName("orphans")
    @GraphQLDescription("The entries of the default workspace that refer to a missing user or group. Refused while an external provider is not available. One call checks 5000 entries at most.")
    @GraphQLRequiresPermission(PERMISSION)
    public OrphanPage getOrphans(
            @GraphQLName("kind") @GraphQLNonNull @GraphQLDescription("The kind of entries to list") EntryKind kind,
            @GraphQLName("offset") @GraphQLDescription("Number of entries to skip: 0 by default, then the nextOffset of the page before") Integer offset,
            @GraphQLName("limit") @GraphQLDescription("Size of the page, 25 by default and 100 at most") Integer limit) {
        final int start = offset == null ? 0 : offset;
        final int size = limit == null ? DEFAULT_LIMIT : limit;
        if (start < 0 || size < 1 || size > MAX_LIMIT) {
            throw new UserCleanupGqlException(Code.INVALID_PAGE);
        }
        try {
            return service.getOrphans(kind, start, size);
        } catch (ProviderUnavailableException e) {
            throw new UserCleanupGqlException(Code.PROVIDER_UNAVAILABLE);
        } catch (RepositoryException e) {
            logger.error("Cannot list the orphan entries of kind {}", kind, e);
            throw new UserCleanupGqlException(Code.READ_FAILED);
        }
    }
}
