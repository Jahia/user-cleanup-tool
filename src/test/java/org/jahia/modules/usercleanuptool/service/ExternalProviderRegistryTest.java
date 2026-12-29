package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.stream.Collectors;

import org.jahia.services.content.JCRStoreProvider;
import org.jahia.services.sites.JahiaSitesService;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.junit.Before;
import org.junit.Test;

public class ExternalProviderRegistryTest {

    private FakeRepository repository;
    private JahiaUserManagerService users;
    private JahiaGroupManagerService groups;
    private ExternalProviderRegistry registry;

    @Before
    public void setUp() throws Exception {
        repository = new FakeRepository();
        users = mock(JahiaUserManagerService.class);
        groups = mock(JahiaGroupManagerService.class);
        JahiaSitesService sites = mock(JahiaSitesService.class);
        when(sites.getSitesNames()).thenReturn(Collections.singletonList("mySite"));
        registry = new ExternalProviderRegistry(repository.template, users, groups, sites);
    }

    private static JCRStoreProvider provider(String key, boolean isAvailable) {
        JCRStoreProvider provider = mock(JCRStoreProvider.class);
        when(provider.getKey()).thenReturn(key);
        when(provider.getMountPoint()).thenReturn("/mount/" + key);
        when(provider.isAvailable()).thenReturn(isAvailable);
        return provider;
    }

    @Test
    public void readsTheExternalProvidersOfTheServerAndOfTheSites() throws Exception {
        JCRStoreProvider internal = provider("default", true);
        JCRStoreProvider serverUsers = provider("ldap", true);
        JCRStoreProvider siteUsers = provider("ldap.site", true);
        JCRStoreProvider siteGroups = provider("ldap.site-groups", false);
        when(users.getProviderList(null, repository.session)).thenReturn(Arrays.asList(internal, serverUsers));
        when(users.getProviderList("mySite", repository.session)).thenReturn(Arrays.asList(internal, siteUsers));
        when(groups.getProviderList("mySite", repository.session)).thenReturn(Arrays.asList(internal, siteGroups));

        assertEquals(Arrays.asList(
                "USER ldap /mount/ldap true", "USER ldap.site /mount/ldap.site true", "GROUP ldap.site-groups /mount/ldap.site-groups false"),
                registry.getProviders().stream()
                        .map(p -> p.getType() + " " + p.getKey() + " " + p.getMountPoint() + " " + p.isAvailable())
                        .collect(Collectors.toList()));
        assertFalse(registry.areAllAvailable());
    }

    @Test
    public void isAvailableWithoutExternalProvider() throws Exception {
        assertEquals(Collections.emptyList(), registry.getProviders());
        assertTrue(registry.areAllAvailable());
    }
}
