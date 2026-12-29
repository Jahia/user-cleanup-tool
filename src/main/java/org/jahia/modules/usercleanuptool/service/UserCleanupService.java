package org.jahia.modules.usercleanuptool.service;

import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import javax.jcr.ItemNotFoundException;
import javax.jcr.RepositoryException;

import org.jahia.modules.usercleanuptool.service.DeletionResult.Status;
import org.jahia.osgi.BundleUtils;
import org.jahia.services.cache.CacheHelper;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRSessionFactory;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.JCRTemplate;
import org.jahia.services.sites.JahiaSitesService;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.jahia.utils.DatabaseUtils;
import org.osgi.framework.FrameworkUtil;
import org.osgi.service.cm.ConfigurationAdmin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lists and deletes the access control entries and the group members that refer to a missing user or group, in the
 * default workspace. It uses system sessions, so its callers must check the permission of the user.
 */
public class UserCleanupService {

    private static final Logger logger = LoggerFactory.getLogger(UserCleanupService.class);
    /** The number of entries that one call can check, so that a large repository without orphan is not read at once. */
    private static final int MAX_CHECKED = 5000;

    private final JCRTemplate template;
    private final OrphanDetector detector;
    private final OrphanScanner scanner;
    private final ExternalProviderRegistry providers;
    private final LookupCaches caches;

    UserCleanupService(JCRTemplate template, OrphanDetector detector, ExternalProviderRegistry providers, LookupCaches caches, int maxChecked) {
        this.template = template;
        this.detector = detector;
        this.scanner = new OrphanScanner(detector, maxChecked);
        this.providers = providers;
        this.caches = caches;
    }

    /** Creates the service on the services of the running Jahia. */
    public static UserCleanupService create() {
        final JCRTemplate template = JCRTemplate.getInstance();
        final JahiaUserManagerService users = JahiaUserManagerService.getInstance();
        final JahiaGroupManagerService groups = JahiaGroupManagerService.getInstance();
        final String configurationFolder = System.getProperty("karaf.etc");
        final LdapConfigurations ldapConfigurations = new LdapConfigurations(
                () -> BundleUtils.getOsgiService(ConfigurationAdmin.class, null),
                () -> BundleUtils.getOsgiService(LdapConfigurations.FACTORY_SERVICE, null),
                configurationFolder == null ? null : new File(configurationFolder));
        final StoppedProviderModules stoppedModules = new StoppedProviderModules(
                () -> FrameworkUtil.getBundle(UserCleanupService.class).getBundleContext().getBundles(),
                new RecordedProviderKeys(DatabaseUtils::getDatasource));
        return new UserCleanupService(template,
                new OrphanDetector(users, groups, JahiaSitesService.getInstance(), new InternalNodes(template)),
                new ExternalProviderRegistry(template, () -> JCRSessionFactory.getInstance().getProviderList(),
                        new RegisteredProviders(() -> BundleUtils.getOsgiService(RegisteredProviders.SERVICE_NAME, null)),
                        ldapConfigurations::withoutProvider, stoppedModules::find),
                new LookupCaches(users, groups, CacheHelper::flushEhcacheByName), MAX_CHECKED);
    }

    public List<ExternalProvider> getProviders() throws RepositoryException {
        return providers.getProviders();
    }

    /**
     * Returns the orphans of a kind, from the given position among the entries of that kind. An entry must be missing in
     * two lookups.
     *
     * @throws ProviderUnavailableException if an external provider is not available, before or after the reading: its
     *         users would look missing
     */
    public OrphanPage getOrphans(EntryKind kind, int offset, int limit) throws RepositoryException, ProviderUnavailableException {
        final Set<String> proven = providers.checkAll();
        caches.forgetMissing(!proven.isEmpty());
        final OrphanPage page = template.doExecuteWithSystemSession(session -> scanner.scan(session, kind, offset, limit));
        if (page.getEntries().isEmpty()) {
            return page;
        }

        caches.forgetMissing(!proven.isEmpty());
        final Map<String, Lookup> second = lookUp(page.getEntries().stream().map(OrphanEntry::getId).collect(Collectors.toList()));
        providers.checkStill(proven);
        return new OrphanPage(page.getEntries().stream().filter(entry -> second.get(entry.getId()).isOrphan()).collect(Collectors.toList()),
                page.getNextOffset());
    }

    /**
     * Deletes the given entries that are orphans, whatever the caller saw in a list. All of them are looked up twice,
     * with a check of the external providers before and after the second time, and an entry must be missing both times.
     *
     * <p>Each deletion has its own session, so that the failure of one does not undo or stop the others.
     *
     * @param actor the name of the user who asks for the deletion, for the log
     */
    public List<DeletionResult> delete(Collection<String> ids, String actor) {
        final Map<String, Lookup> first = lookUp(new LinkedHashSet<>(ids));
        final List<String> candidates = first.keySet().stream().filter(id -> first.get(id).isOrphan()).collect(Collectors.toList());
        final Map<String, Lookup> second = candidates.isEmpty() ? Collections.emptyMap() : confirm(candidates, first);
        return first.keySet().stream()
                .map(id -> deleteOrRefuse(id, second.getOrDefault(id, first.get(id)), actor))
                .collect(Collectors.toList());
    }

    private Map<String, Lookup> confirm(List<String> candidates, Map<String, Lookup> first) {
        try {
            final Set<String> proven = providers.checkAll();
            caches.forgetMissing(!proven.isEmpty());
            final Map<String, Lookup> second = lookUp(candidates);
            providers.checkStill(proven);
            return second;
        } catch (ProviderUnavailableException e) {
            return candidates.stream().collect(Collectors.toMap(id -> id, id -> first.get(id).refusedFor(Status.PROVIDER_UNAVAILABLE)));
        }
    }

    /** Looks up each entry in a new session, as a session keeps the nodes that it already read. */
    private Map<String, Lookup> lookUp(Collection<String> ids) {
        final Map<String, Lookup> lookups = new LinkedHashMap<>();
        try {
            return template.doExecuteWithSystemSession(session -> {
                for (String id : ids) {
                    lookups.put(id, lookUp(session, id));
                }
                return lookups;
            });
        } catch (RepositoryException e) {
            logger.error("Cannot open a session to check the entries", e);
            return ids.stream().collect(Collectors.toMap(id -> id, id -> Lookup.refused(null, Status.FAILED), (a, b) -> a, LinkedHashMap::new));
        }
    }

    private Lookup lookUp(JCRSessionWrapper session, String id) {
        try {
            final JCRNodeWrapper node = session.getNodeByIdentifier(id);
            final Optional<EntryKind> kind = EntryKind.of(node);
            if (!kind.isPresent()) {
                return Lookup.refused(node.getPath(), Status.WRONG_TYPE);
            }
            if (!detector.isOrphan(kind.get(), node)) {
                return Lookup.refused(node.getPath(), Status.NOT_ORPHAN);
            }
            return Lookup.orphan(node.getPath(), kind.get(), kind.get().getReference(node));
        } catch (ItemNotFoundException e) {
            return Lookup.refused(null, Status.NOT_FOUND);
        } catch (RepositoryException | RuntimeException e) {
            logger.error("Cannot check the entry {}", LogText.of(id), e);
            return Lookup.refused(null, Status.FAILED);
        }
    }

    private DeletionResult deleteOrRefuse(String id, Lookup lookup, String actor) {
        if (!lookup.isOrphan()) {
            return refuse(id, lookup.getPath(), lookup.getRefusal(), actor);
        }
        try {
            return template.doExecuteWithSystemSession(session -> deleteOne(session, id, lookup, actor));
        } catch (RepositoryException | RuntimeException e) {
            logger.error("User {} could not delete the entry {}", LogText.of(actor), LogText.of(id), e);
            return new DeletionResult(id, null, Status.FAILED);
        }
    }

    private static DeletionResult deleteOne(JCRSessionWrapper session, String id, Lookup lookup, String actor) throws RepositoryException {
        final JCRNodeWrapper node;
        try {
            node = session.getNodeByIdentifier(id);
        } catch (ItemNotFoundException e) {
            return refuse(id, null, Status.NOT_FOUND, actor);
        }
        if (!lookup.isAbout(node)) {
            return refuse(id, node.getPath(), Status.NOT_ORPHAN, actor);
        }
        final String path = node.getPath();
        node.remove();
        session.save();
        if (logger.isInfoEnabled()) {
            logger.info("User {} deleted the {} {}, which referred to {}", LogText.of(actor), lookup.getKind(), LogText.of(path), LogText.of(lookup.getReference()));
        }
        return new DeletionResult(id, path, Status.DELETED);
    }

    private static DeletionResult refuse(String id, String path, Status status, String actor) {
        if (logger.isWarnEnabled()) {
            logger.warn("Refused to delete the node {} ({}) for user {}: {}", LogText.of(id), LogText.of(path), LogText.of(actor), status);
        }
        return new DeletionResult(id, path, status);
    }
}
