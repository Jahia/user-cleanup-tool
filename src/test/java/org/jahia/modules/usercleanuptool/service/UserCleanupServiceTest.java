package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import javax.jcr.RepositoryException;

import org.jahia.modules.usercleanuptool.service.DeletionResult.Status;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.junit.Before;
import org.junit.Test;

public class UserCleanupServiceTest {

    private FakeRepository repository;
    private JahiaUserManagerService users;
    private JahiaGroupManagerService groups;
    private ExternalProviderRegistry providers;
    private Runnable cacheFlush;
    private UserCleanupService service;

    @Before
    public void setUp() throws Exception {
        repository = new FakeRepository();
        users = mock(JahiaUserManagerService.class);
        when(users.getRootUserName()).thenReturn("root");
        when(users.userExists("bob")).thenReturn(true);
        groups = mock(JahiaGroupManagerService.class);
        providers = mock(ExternalProviderRegistry.class);
        when(providers.areAllAvailable()).thenReturn(true);
        cacheFlush = mock(Runnable.class);
        service = new UserCleanupService(repository.template, new OrphanDetector(users, groups), providers, cacheFlush);
    }

    private static List<String> ids(OrphanPage page) {
        return page.getEntries().stream().map(OrphanEntry::getId).collect(Collectors.toList());
    }

    private List<String> delete(String... ids) {
        return service.delete(Arrays.asList(ids), "admin").stream()
                .map(result -> result.getId() + " " + result.getStatus())
                .collect(Collectors.toList());
    }

    // List

    @Test
    public void listsTheOrphansOfTheKindOnly() throws Exception {
        repository.ace("ace-gone", "u:gone");
        repository.ace("ace-bob", "u:bob");
        repository.member("member-gone", "missing-id");

        assertEquals(Collections.singletonList("ace-gone"), ids(service.getOrphans(EntryKind.ACE, 0, 25)));
        assertEquals(Collections.singletonList("member-gone"), ids(service.getOrphans(EntryKind.MEMBER, 0, 25)));
    }

    @Test
    public void describesAnOrphan() throws Exception {
        repository.ace("ace-gone", "u:gone");

        OrphanEntry entry = service.getOrphans(EntryKind.ACE, 0, 25).getEntries().get(0);

        assertEquals("ace-gone", entry.getName());
        assertEquals("/sites/mySite/home/j:acl/ace-gone", entry.getPath());
        assertEquals("jnt:ace", entry.getNodeType());
        assertEquals("u:gone", entry.getReference());
    }

    @Test
    public void readsTheListByPagesAndSaysWhetherAnotherOneFollows() throws Exception {
        for (int i = 0; i < 50; i++) {
            repository.ace("gone-" + i, "u:gone-" + i);
            repository.ace("bob-" + i, "u:bob");
        }

        OrphanPage first = service.getOrphans(EntryKind.ACE, 0, 25);
        OrphanPage second = service.getOrphans(EntryKind.ACE, 25, 25);
        OrphanPage third = service.getOrphans(EntryKind.ACE, 50, 25);

        assertEquals(25, first.getEntries().size());
        assertTrue(first.hasMore());
        assertEquals("gone-25", ids(second).get(0));
        assertEquals(25, second.getEntries().size());
        assertFalse(second.hasMore());
        assertEquals(Collections.emptyList(), ids(third));
        assertFalse(third.hasMore());
    }

    @Test
    public void listsNothingWhileAProviderIsNotAvailable() throws Exception {
        repository.ace("ldap-user", "u:ldap-user");
        when(providers.areAllAvailable()).thenReturn(false);

        assertThrows(ProviderUnavailableException.class, () -> service.getOrphans(EntryKind.ACE, 0, 25));
    }

    @Test
    public void flushesTheCachesBeforeItReadsTheList() throws Exception {
        service.getOrphans(EntryKind.ACE, 0, 25);

        verify(cacheFlush).run();
    }

    // Deletion

    @Test
    public void deletesTheChosenOrphansAndNothingElse() throws Exception {
        repository.ace("ace-gone", "u:gone");
        repository.ace("ace-other", "u:other");
        repository.member("member-gone", "missing-id");

        assertEquals(Arrays.asList("ace-gone DELETED", "member-gone DELETED"), delete("ace-gone", "member-gone"));

        assertFalse(repository.contains("ace-gone"));
        assertFalse(repository.contains("member-gone"));
        assertTrue(repository.contains("ace-other"));
        verify(repository.session, times(2)).save();
        verify(cacheFlush, times(2)).run();
    }

    @Test
    public void refusesAnEntryWhoseUserOrGroupExists() throws Exception {
        repository.node("group-id", "jnt:group", "/groups/staff");
        repository.ace("ace-bob", "u:bob");
        repository.ace("ace-guest", "u:guest");
        repository.member("member-group", "group-id");

        assertEquals(Arrays.asList("ace-bob NOT_ORPHAN", "ace-guest NOT_ORPHAN", "member-group NOT_ORPHAN"),
                delete("ace-bob", "ace-guest", "member-group"));

        assertTrue(repository.contains("ace-bob") && repository.contains("ace-guest") && repository.contains("member-group"));
        verify(repository.session, never()).save();
    }

    @Test
    public void refusesAnEntryWhoseUserCameBackSinceTheList() throws Exception {
        repository.ace("ace", "u:carol");
        assertEquals(Collections.singletonList("ace"), ids(service.getOrphans(EntryKind.ACE, 0, 25)));
        when(users.userExists("carol")).thenReturn(true);

        assertEquals(Collections.singletonList("ace NOT_ORPHAN"), delete("ace"));
        assertTrue(repository.contains("ace"));
    }

    @Test
    public void refusesEveryOtherTypeOfNode() throws Exception {
        repository.node("page", "jnt:page", "/sites/mySite/home");
        repository.node("user", "jnt:user", "/users/bob");
        repository.node("sub-member", "jnt:specialMember", "/groups/staff/j:members/bob");

        assertEquals(Arrays.asList("page WRONG_TYPE", "user WRONG_TYPE", "sub-member WRONG_TYPE"), delete("page", "user", "sub-member"));

        assertTrue(repository.contains("page") && repository.contains("user") && repository.contains("sub-member"));
        verify(repository.session, never()).save();
    }

    @Test
    public void refusesWhileAProviderIsNotAvailable() throws Exception {
        repository.ace("ldap-user", "u:ldap-user");
        when(providers.areAllAvailable()).thenReturn(false);

        assertEquals(Collections.singletonList("ldap-user PROVIDER_UNAVAILABLE"), delete("ldap-user"));
        assertTrue(repository.contains("ldap-user"));
    }

    @Test
    public void reportsAnUnknownEntryAndHandlesARepeatedOneOnce() throws Exception {
        repository.ace("gone", "u:gone");

        assertEquals(Arrays.asList("unknown NOT_FOUND", "gone DELETED"), delete("unknown", "gone", "gone"));
    }

    @Test
    public void goesOnAfterAFailure() throws Exception {
        JCRNodeWrapper locked = repository.ace("locked", "u:gone");
        doThrow(new RepositoryException("locked")).when(locked).remove();
        JCRNodeWrapper broken = repository.ace("broken", "u:gone");
        doThrow(new IllegalStateException("broken")).when(broken).remove();
        repository.ace("gone", "u:gone");

        assertEquals(Arrays.asList("locked FAILED", "broken FAILED", "gone DELETED"), delete("locked", "broken", "gone"));
    }

    @Test
    public void usesASessionForEachEntry() throws Exception {
        repository.ace("a", "u:gone");
        repository.ace("b", "u:gone");

        delete("a", "b");

        verify(repository.template, times(2)).doExecuteWithSystemSession(any());
    }
}
