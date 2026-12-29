package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.List;
import java.util.Set;

import org.junit.Test;
import org.osgi.framework.Bundle;

public class StoppedProviderModulesTest {

    private static final String API = "javax.jcr;version=\"[2.0,3)\",org.jahia.modules.external.users;version=\"[2.0,3)\"";

    private final List<Bundle> bundles = new ArrayList<>();
    private Set<String> recorded = new HashSet<>(Arrays.asList("sso.users", "sso.groups", "a-mount-point"));

    private void bundle(String name, int state, String header, String value) {
        Bundle bundle = mock(Bundle.class);
        Hashtable<String, String> headers = new Hashtable<>();
        headers.put(header, value);
        when(bundle.getSymbolicName()).thenReturn(name);
        when(bundle.getState()).thenReturn(state);
        when(bundle.getHeaders(anyString())).thenReturn(headers);
        bundles.add(bundle);
    }

    private List<String> find(String... runningKeys) {
        return new StoppedProviderModules(() -> bundles.toArray(new Bundle[0]), () -> recorded).find(new HashSet<>(Arrays.asList(runningKeys)));
    }

    @Test
    public void findsAStoppedModuleWhenAProviderOfThisServerIsGone() {
        bundle("sso", Bundle.RESOLVED, "Import-Package", API);
        bundle("external-provider-users-groups", Bundle.ACTIVE, "Export-Package", API);
        bundle("news", Bundle.RESOLVED, "Import-Package", "javax.jcr");

        assertEquals(Collections.singletonList("sso"), find());
        assertEquals("one of the two is still missing", Collections.singletonList("sso"), find("sso.users"));
    }

    @Test
    public void findsTheStoppedModuleOfTheProvidersThemselves() {
        bundle("external-provider-users-groups", Bundle.INSTALLED, "Export-Package", API);

        assertEquals(Collections.singletonList("external-provider-users-groups"), find());
    }

    /** A module that was installed but never gave a user must not block a server without directory. */
    @Test
    public void acceptsAStoppedModuleOnAServerThatNeverHadAProvider() {
        bundle("sso", Bundle.RESOLVED, "Import-Package", API);
        recorded = Collections.singleton("a-mount-point");

        assertEquals(Collections.emptyList(), find());
    }

    @Test
    public void acceptsAStoppedModuleWhenEveryKnownProviderIsRunning() {
        bundle("sso", Bundle.RESOLVED, "Import-Package", API);

        assertEquals(Collections.emptyList(), find("sso.users", "sso.groups"));
    }

    @Test
    public void acceptsTheOldVersionOfARunningModule() {
        bundle("sso", Bundle.RESOLVED, "Import-Package", API);
        bundle("sso", Bundle.ACTIVE, "Import-Package", API);

        assertEquals(Collections.emptyList(), find());
    }

    /** The configurations of the LDAP module say more: without one, its directory was removed on purpose. */
    @Test
    public void leavesTheLdapModuleToItsConfigurations() {
        bundle("ldap", Bundle.RESOLVED, "Import-Package", API);

        assertEquals(Collections.emptyList(), find());
    }

    @Test
    public void failsWhenTheKnownProvidersCannotBeRead() {
        bundle("sso", Bundle.RESOLVED, "Import-Package", API);
        final StoppedProviderModules modules = new StoppedProviderModules(() -> bundles.toArray(new Bundle[0]), () -> {
            throw new IllegalStateException("unreadable");
        });
        final Set<String> noKeys = Collections.emptySet();

        assertThrows(IllegalStateException.class, () -> modules.find(noKeys));
    }
}
