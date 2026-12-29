package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import javax.jcr.NodeIterator;
import javax.jcr.RepositoryException;
import javax.jcr.query.Query;
import javax.jcr.query.QueryManager;
import javax.jcr.query.QueryResult;

import org.jahia.services.content.JCRStoreProvider;
import org.junit.Before;
import org.junit.Test;

public class ExternalProviderRegistryTest {

    private static final String USERS = "/users/providers/ldap";
    private static final String GROUPS = "/groups/providers/ldap";

    private FakeRepository repository;
    private List<JCRStoreProvider> mounted;
    private List<JCRStoreProvider> registered;
    private final List<String> configured = new ArrayList<>();
    private final List<String> stoppedModules = new ArrayList<>();
    private ExternalProviderRegistry registry;

    @Before
    public void setUp() throws Exception {
        repository = new FakeRepository();
        mounted = new ArrayList<>();
        registered = new ArrayList<>();
        mounted.add(provider("default", "/", true));
        registry = new ExternalProviderRegistry(repository.template, () -> mounted, () -> registered,
                keys -> configured.stream().filter(key -> !keys.contains(key)).map(key -> key + ".cfg").collect(Collectors.toList()),
                keys -> stoppedModules);
    }

    /** A provider that answers. It gives one user and one group, unless {@code hasEntries} is false. */
    private JCRStoreProvider provider(String key, String mountPoint, boolean hasEntries) throws RepositoryException {
        JCRStoreProvider provider = mock(JCRStoreProvider.class);
        when(provider.getKey()).thenReturn(key);
        when(provider.getMountPoint()).thenReturn(mountPoint);
        when(provider.isDefault()).thenReturn("/".equals(mountPoint));
        when(provider.isInitialized()).thenReturn(true);
        when(provider.isAvailable()).thenReturn(true);
        NodeIterator nodes = mock(NodeIterator.class);
        when(nodes.hasNext()).thenReturn(hasEntries);
        QueryResult result = mock(QueryResult.class);
        when(result.getNodes()).thenReturn(nodes);
        Query query = mock(Query.class);
        when(query.execute()).thenReturn(result);
        QueryManager queryManager = mock(QueryManager.class);
        when(queryManager.createQuery(anyString(), eq(Query.JCR_SQL2))).thenReturn(query);
        when(provider.getQueryManager(repository.session)).thenReturn(queryManager);
        return provider;
    }

    private JCRStoreProvider start(String key, String mountPoint, boolean hasEntries) throws RepositoryException {
        JCRStoreProvider provider = provider(key, mountPoint, hasEntries);
        mounted.add(provider);
        registered.add(provider);
        return provider;
    }

    private List<String> describe() throws RepositoryException {
        return registry.getProviders().stream()
                .map(p -> p.getType() + " " + p.getKey() + " " + p.getMountPoint() + " " + p.getState() + " " + p.isAvailable())
                .collect(Collectors.toList());
    }

    private void assertRefused() {
        assertThrows(ProviderUnavailableException.class, () -> registry.checkAll());
    }

    @Test
    public void readsTheExternalProvidersOfTheServerAndOfTheSites() throws Exception {
        start("ldap.groups", GROUPS, true);
        start("ldap.users", USERS, true);
        start("intranet.users", "/sites/mySite/users/providers/intranet", true);
        mounted.add(provider("files", "/mounts/files", true));
        mounted.add(provider("legacy", "/users/providers/legacy", true)); // mounted by another module

        assertEquals(Arrays.asList(
                "USER intranet.users /sites/mySite/users/providers/intranet AVAILABLE true",
                "USER ldap.users /users/providers/ldap AVAILABLE true",
                "USER legacy /users/providers/legacy AVAILABLE true",
                "GROUP ldap.groups /groups/providers/ldap AVAILABLE true"), describe());
        assertEquals(new HashSet<>(Arrays.asList(USERS, GROUPS, "/sites/mySite/users/providers/intranet", "/users/providers/legacy")),
                registry.checkAll());
    }

    @Test
    public void acceptsAServerWithoutExternalProvider() throws Exception {
        assertEquals(Collections.emptyList(), describe());
        assertEquals(Collections.emptySet(), registry.checkAll());
    }

    /** After some errors, the LDAP module unmounts its provider: it leaves the mounted ones but stays registered. */
    @Test
    public void refusesARegisteredProviderThatIsNotMounted() throws Exception {
        JCRStoreProvider ldap = start("ldap.users", USERS, true);
        mounted.remove(ldap);

        assertEquals(Collections.singletonList("USER ldap.users /users/providers/ldap NOT_MOUNTED false"), describe());
        assertRefused();
        verify(ldap, never()).isAvailable();
    }

    @Test
    public void refusesAProviderThatIsNotInitialized() throws Exception {
        when(start("ldap.users", USERS, true).isInitialized()).thenReturn(false);

        assertEquals(Collections.singletonList("USER ldap.users /users/providers/ldap NOT_MOUNTED false"), describe());
        assertRefused();
    }

    /** The LDAP provider says that it is available during its first errors, and its searches then find nobody. */
    @Test
    public void refusesAProviderThatSaysItIsAvailableButGivesNobody() throws Exception {
        start("ldap.users", USERS, false);

        assertEquals(Collections.singletonList("USER ldap.users /users/providers/ldap NO_ENTRY false"), describe());
        assertRefused();
    }

    @Test
    public void refusesWhenOnlyTheGroupsOfTheDirectoryCannotBeRead() throws Exception {
        start("ldap.users", USERS, true);
        start("ldap.groups", GROUPS, false);

        assertRefused();
    }

    @Test
    public void refusesAProviderThatIsNotAvailableOrFails() throws Exception {
        JCRStoreProvider stopped = start("a.users", "/users/providers/a", true);
        when(stopped.isAvailable()).thenReturn(false);
        JCRStoreProvider broken = start("b.users", "/users/providers/b", true);
        when(broken.isAvailable()).thenThrow(new IllegalStateException("broken"));
        JCRStoreProvider unreadable = start("c.users", "/users/providers/c", true);
        when(unreadable.getQueryManager(repository.session)).thenThrow(new RepositoryException("unreadable"));

        assertEquals(Arrays.asList("NOT_AVAILABLE", "NOT_AVAILABLE", "NOT_AVAILABLE"),
                registry.getProviders().stream().map(p -> p.getState().name()).collect(Collectors.toList()));
        assertRefused();
    }

    @Test
    public void refusesWhenTheRegisteredProvidersCannotBeRead() {
        registry = new ExternalProviderRegistry(repository.template, () -> mounted, () -> {
            throw new IllegalStateException("unreadable");
        }, keys -> Collections.emptyList(), keys -> Collections.emptyList());

        assertRefused();
    }

    @Test
    public void refusesWhenAProviderDisappearedSinceTheFirstCheck() throws Exception {
        start("ldap.users", USERS, true);
        assertEquals(Collections.singleton(USERS), registry.checkAll());
        registry.checkStill(Collections.singleton(USERS));

        mounted.remove(1);
        registered.clear();

        assertThrows(ProviderUnavailableException.class, () -> registry.checkStill(Collections.singleton(USERS)));
    }

    /** Jahia forgets the providers of the LDAP module when it stops, but the configuration stays. */
    @Test
    public void refusesAConfigurationWhoseModuleIsStopped() throws Exception {
        configured.add("ldap");
        start("ldap.users", USERS, true);
        start("ldap.groups", GROUPS, true);
        assertEquals(new HashSet<>(Arrays.asList(USERS, GROUPS)), registry.checkAll());

        mounted.subList(1, 3).clear();
        registered.clear();

        assertEquals(Collections.singletonList("USER_OR_GROUP ldap.cfg null CONFIGURATION_WITHOUT_PROVIDER false"), describe());
        assertRefused();

        configured.clear(); // removed on purpose
        assertEquals(Collections.emptySet(), registry.checkAll());
    }

    @Test
    public void refusesAStoppedModuleWhoseProviderIsNotRunning() throws Exception {
        stoppedModules.add("sso");

        assertEquals(Collections.singletonList("USER_OR_GROUP sso null MODULE_STOPPED false"), describe());
        assertRefused();
    }
}
