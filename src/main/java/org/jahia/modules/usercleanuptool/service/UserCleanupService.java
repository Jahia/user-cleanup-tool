package org.jahia.modules.usercleanuptool.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import javax.jcr.ItemNotFoundException;
import javax.jcr.RepositoryException;
import javax.jcr.query.Query;

import org.jahia.modules.usercleanuptool.service.DeletionResult.Status;
import org.jahia.osgi.BundleUtils;
import org.jahia.services.cache.CacheHelper;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRSessionFactory;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.JCRTemplate;
import org.jahia.services.query.ScrollableQuery;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lists and deletes the access control entries and the group members that refer to a missing user or group, in the
 * default workspace. It uses system sessions, so its callers must check the permission of the user.
 */
public class UserCleanupService {

    private static final Logger logger = LoggerFactory.getLogger(UserCleanupService.class);
    private static final int QUERY_STEP = 30;
    private static final String[] USER_AND_GROUP_CACHES = {
        "LDAPUsersCache",
        "LDAPGroupCache",
        "org.jahia.services.usermanager.JahiaGroupManagerService.membershipCache",
        "org.jahia.services.usermanager.JahiaUserManagerService.userPathByUserNameCache",
        "org.jahia.services.usermanager.JahiaGroupManagerService.groupPathByGroupNameCache"
    };

    private final JCRTemplate template;
    private final OrphanDetector detector;
    private final ExternalProviderRegistry providers;
    private final Runnable cacheFlush;

    UserCleanupService(JCRTemplate template, OrphanDetector detector, ExternalProviderRegistry providers, Runnable cacheFlush) {
        this.template = template;
        this.detector = detector;
        this.providers = providers;
        this.cacheFlush = cacheFlush;
    }

    /** Creates the service on the services of the running Jahia. */
    public static UserCleanupService create() {
        final JCRTemplate template = JCRTemplate.getInstance();
        final JahiaUserManagerService users = JahiaUserManagerService.getInstance();
        final JahiaGroupManagerService groups = JahiaGroupManagerService.getInstance();
        return new UserCleanupService(template, new OrphanDetector(users, groups),
                new ExternalProviderRegistry(template, () -> JCRSessionFactory.getInstance().getProviderList(),
                        new RegisteredProviders(() -> BundleUtils.getOsgiService(RegisteredProviders.SERVICE, null))),
                UserCleanupService::flushUserAndGroupCaches);
    }

    public List<ExternalProvider> getProviders() throws RepositoryException {
        return providers.getProviders();
    }

    /**
     * Returns the orphans of a kind, from the given position.
     *
     * @throws ProviderUnavailableException if an external provider is not available: its users would look missing
     */
    public OrphanPage getOrphans(EntryKind kind, int offset, int limit) throws RepositoryException, ProviderUnavailableException {
        providers.checkAll();
        cacheFlush.run();
        final List<OrphanEntry> found = template.doExecuteWithSystemSession(session -> findOrphans(session, kind, offset, limit + 1));
        final boolean hasMore = found.size() > limit;
        return new OrphanPage(hasMore ? found.subList(0, limit) : found, hasMore);
    }

    private List<OrphanEntry> findOrphans(JCRSessionWrapper session, EntryKind kind, int offset, int capacity) throws RepositoryException {
        final List<JCRNodeWrapper> nodes = new ArrayList<>();
        final Query query = session.getWorkspace().getQueryManager().createQuery(kind.getQuery(), Query.JCR_SQL2);
        new ScrollableQuery(QUERY_STEP, query).execute(new Scroller(node -> detector.isOrphan(kind, node), nodes, capacity, offset));

        final List<OrphanEntry> entries = new ArrayList<>();
        for (JCRNodeWrapper node : nodes) {
            entries.add(new OrphanEntry(node.getIdentifier(), node.getName(), node.getPath(), node.getPrimaryNodeTypeName(), kind.getReference(node)));
        }
        return entries;
    }

    /**
     * Deletes the given entries. Each one is checked again first, whatever the caller saw in a list, and has its own
     * session, so that the failure of one does not undo or stop the others.
     *
     * @param actor the name of the user who asks for the deletion, for the log
     */
    public List<DeletionResult> delete(Collection<String> ids, String actor) {
        cacheFlush.run();
        final List<DeletionResult> results = new LinkedHashSet<>(ids).stream()
                .map(id -> deleteOne(id, actor))
                .collect(Collectors.toList());
        if (results.stream().anyMatch(result -> result.getStatus() == Status.DELETED)) {
            cacheFlush.run();
        }
        return results;
    }

    private DeletionResult deleteOne(String id, String actor) {
        try {
            return template.doExecuteWithSystemSession(session -> deleteOne(session, id, actor));
        } catch (RepositoryException | RuntimeException e) {
            logger.error("User {} could not delete the entry {}", forLog(actor), forLog(id), e);
            return new DeletionResult(id, null, Status.FAILED);
        }
    }

    private DeletionResult deleteOne(JCRSessionWrapper session, String id, String actor) throws RepositoryException {
        final JCRNodeWrapper node;
        try {
            node = session.getNodeByIdentifier(id);
        } catch (ItemNotFoundException e) {
            return refuse(id, null, Status.NOT_FOUND, actor);
        }

        final String path = node.getPath();
        final Optional<EntryKind> kind = EntryKind.of(node);
        if (!kind.isPresent()) {
            return refuse(id, path, Status.WRONG_TYPE, actor);
        }
        if (!detector.isOrphan(kind.get(), node)) {
            return refuse(id, path, Status.NOT_ORPHAN, actor);
        }
        // After the lookup, because a provider that stops answering makes its users look missing
        try {
            providers.checkAll();
        } catch (ProviderUnavailableException e) {
            return refuse(id, path, Status.PROVIDER_UNAVAILABLE, actor);
        }

        final String reference = kind.get().getReference(node);
        node.remove();
        session.save();
        logger.info("User {} deleted the {} {}, which referred to {}", forLog(actor), kind.get(), forLog(path), forLog(reference));
        return new DeletionResult(id, path, Status.DELETED);
    }

    private static DeletionResult refuse(String id, String path, Status status, String actor) {
        logger.warn("Refused to delete the node {} ({}) for user {}: {}", forLog(id), forLog(path), forLog(actor), status);
        return new DeletionResult(id, path, status);
    }

    /** Keeps a value that comes from a request or from the repository on one line of the log. */
    private static String forLog(String value) {
        return value == null ? "nothing" : value.replaceAll("\\p{Cntrl}", "_");
    }

    /** Without this, a user who was just created or deleted would keep its former state. */
    private static void flushUserAndGroupCaches() {
        for (String cache : USER_AND_GROUP_CACHES) {
            CacheHelper.flushEhcacheByName(cache, true);
        }
    }
}
