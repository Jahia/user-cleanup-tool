package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.jcr.ItemNotFoundException;
import javax.jcr.RepositoryException;

import org.jahia.modules.usercleanuptool.service.DeletionResult.Status;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.sites.JahiaSitesService;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.jahia.services.usermanager.JahiaUserSplittingRule;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InOrder;

public class UserCleanupServiceTest {

    private static final Set<String> LDAP = Collections.singleton("/users/providers/ldap");

    private static final int MAX_CHECKED = 200;

    private FakeRepository repository;
    private JahiaUserManagerService users;
    private JahiaGroupManagerService groups;
    private ExternalProviderRegistry providers;
    private LookupCaches caches;
    private UserCleanupService service;

    @Before
    public void setUp() throws Exception {
        repository = new FakeRepository();
        users = mock(JahiaUserManagerService.class);
        when(users.getRootUserName()).thenReturn("root");
        when(users.userExists("bob")).thenReturn(true);
        groups = mock(JahiaGroupManagerService.class);
        providers = mock(ExternalProviderRegistry.class);
        when(providers.checkAll()).thenReturn(LDAP);
        JahiaUserSplittingRule splittingRule = mock(JahiaUserSplittingRule.class);
        when(splittingRule.getRelativePathForUsername(anyString())).thenAnswer(call -> "/aa/bb/cc/" + call.getArgument(0));
        when(users.getUserSplittingRule()).thenReturn(splittingRule);
        caches = mock(LookupCaches.class);
        service = new UserCleanupService(repository.template,
                new OrphanDetector(users, groups, mock(JahiaSitesService.class), new InternalNodes(repository.template)), providers, caches, MAX_CHECKED);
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

    /** The offset is a position among the checked entries, so that a page does not check again those of the pages before. */
    @Test
    public void readsTheListByPagesAndSaysWhereTheNextOneStarts() throws Exception {
        for (int i = 0; i < 100; i++) {
            repository.ace("gone-" + i, "u:gone-" + i);
            repository.ace("bob-" + i, "u:bob");
        }

        List<String> found = new ArrayList<>();
        List<Integer> offsets = new ArrayList<>();
        Integer offset = 0;
        while (offset != null) {
            OrphanPage page = service.getOrphans(EntryKind.ACE, offset, 30);
            assertTrue(page.getEntries().size() <= 30);
            found.addAll(ids(page));
            offset = page.getNextOffset();
            offsets.add(offset);
        }

        assertEquals(IntStream.range(0, 100).mapToObj(i -> "gone-" + i).collect(Collectors.toList()), found);
        assertEquals(Arrays.asList(59, 119, 179, null), offsets);
    }

    @Test
    public void saysThatTheListEndsWhenTheLastEntryFillsThePage() throws Exception {
        for (int i = 0; i < 100; i++) {
            repository.ace("gone-" + i, "u:gone");
        }

        assertNull(service.getOrphans(EntryKind.ACE, 0, 100).getNextOffset());
        assertNull(service.getOrphans(EntryKind.ACE, 100, 100).getNextOffset());
    }

    @Test
    public void stopsAfterALimitedNumberOfEntriesAndSaysThatTheCheckIsIncomplete() throws Exception {
        for (int i = 0; i < MAX_CHECKED + 10; i++) {
            repository.ace("bob-" + i, "u:bob");
        }
        repository.ace("gone", "u:gone");

        OrphanPage first = service.getOrphans(EntryKind.ACE, 0, 25);

        assertEquals(Collections.emptyList(), ids(first));
        assertEquals(Integer.valueOf(MAX_CHECKED), first.getNextOffset());
        verify(users, times(MAX_CHECKED)).userExists("bob");
        OrphanPage second = service.getOrphans(EntryKind.ACE, MAX_CHECKED, 25);
        assertEquals(Collections.singletonList("gone"), ids(second));
        assertNull(second.getNextOffset());
    }

    /** A damaged search index gives null for a node that no longer exists. */
    @Test
    public void goesOnAfterANodeThatTheIndexCannotGive() throws Exception {
        repository.ace("gone-1", "u:gone");
        repository.addMissingNode("ghost");
        repository.ace("gone-2", "u:gone");

        OrphanPage page = service.getOrphans(EntryKind.ACE, 0, 25);

        assertEquals(Arrays.asList("gone-1", "gone-2"), ids(page));
        assertNull(page.getNextOffset());
    }

    @Test
    public void listsNothingWhileAProviderIsNotAvailable() throws Exception {
        repository.ace("ldap-user", "u:ldap-user");
        when(providers.checkAll()).thenThrow(new ProviderUnavailableException());

        assertThrows(ProviderUnavailableException.class, () -> service.getOrphans(EntryKind.ACE, 0, 25));
    }

    @Test
    public void listsNothingWhenAProviderFailsDuringTheReading() throws Exception {
        repository.ace("ldap-user", "u:ldap-user");
        repository.member("ldap-member", "ldap-user-id");
        doThrow(new ProviderUnavailableException()).when(providers).checkStill(LDAP);

        assertThrows(ProviderUnavailableException.class, () -> service.getOrphans(EntryKind.ACE, 0, 25));
        assertThrows(ProviderUnavailableException.class, () -> service.getOrphans(EntryKind.MEMBER, 0, 25));
    }

    /** A failed lookup is kept as "missing" in a cache for ten minutes, longer than the failure itself. */
    @Test
    public void listsOnlyWhatIsMissingTwice() throws Exception {
        repository.ace("ldap-user", "u:ldap-user");
        repository.ace("gone", "u:gone");
        when(users.userExists("ldap-user")).thenReturn(false, true);

        assertEquals(Collections.singletonList("gone"), ids(service.getOrphans(EntryKind.ACE, 0, 25)));
    }

    @Test
    public void forgetsTheMissingUsersBeforeEachOfTheTwoLookups() throws Exception {
        repository.ace("gone", "u:gone");

        service.getOrphans(EntryKind.ACE, 0, 25);

        InOrder order = inOrder(providers, caches, users);
        order.verify(providers).checkAll();
        order.verify(caches).forgetMissing(true);
        order.verify(users).userExists("gone");
        order.verify(caches).forgetMissing(true);
        order.verify(users).userExists("gone");
        order.verify(providers).checkStill(LDAP);
        order.verifyNoMoreInteractions();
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
        when(providers.checkAll()).thenThrow(new ProviderUnavailableException());

        assertEquals(Collections.singletonList("ldap-user PROVIDER_UNAVAILABLE"), delete("ldap-user"));
        assertTrue(repository.contains("ldap-user"));
    }

    /** The first lookup fails for a user and for a member of the directory, which answers again right after it. */
    @Test
    public void deletesOnlyWhatIsMissingTwice() throws Exception {
        repository.ace("ldap-user", "u:ldap-user");
        repository.ace("ldap-group", "g:ldap-group");
        repository.member("ldap-member", "ldap-user-id");
        repository.ace("gone", "u:gone");
        when(users.userExists("ldap-user")).thenReturn(false, true);
        when(groups.groupExists(null, "ldap-group")).thenReturn(false, true);
        doThrow(new ItemNotFoundException("ldap-user-id")).doReturn(mock(JCRNodeWrapper.class))
                .when(repository.session).getNodeByIdentifier("ldap-user-id");

        assertEquals(Arrays.asList("ldap-user NOT_ORPHAN", "ldap-group NOT_ORPHAN", "ldap-member NOT_ORPHAN", "gone DELETED"),
                delete("ldap-user", "ldap-group", "ldap-member", "gone"));
        assertTrue(repository.contains("ldap-user") && repository.contains("ldap-group") && repository.contains("ldap-member"));
    }

    /**
     * The session keeps only the first error of its providers, the "not found" of the default one. So the failure of the
     * directory is invisible in the answer for a member, and only the check of the providers can stop the deletion.
     */
    @Test
    public void keepsAMemberWhenTheDirectoryFailsBehindANotFoundError() throws Exception {
        repository.member("ldap-member", "ldap-user-id");
        doThrow(new ItemNotFoundException("ldap-user-id")).when(repository.session).getNodeByIdentifier("ldap-user-id");
        doThrow(new ProviderUnavailableException()).when(providers).checkStill(LDAP);

        assertEquals(Collections.singletonList("ldap-member PROVIDER_UNAVAILABLE"), delete("ldap-member"));
        assertTrue(repository.contains("ldap-member"));
        verify(repository.session, never()).save();
    }

    @Test
    public void checksTheProvidersOnceForTheWholeBatchAroundTheSecondLookup() throws Exception {
        repository.ace("a", "u:gone");
        repository.ace("b", "u:gone");
        repository.ace("bob", "u:bob");

        delete("a", "b", "bob");

        InOrder order = inOrder(providers, caches, repository.session);
        order.verify(providers).checkAll();
        order.verify(caches).forgetMissing(true);
        order.verify(providers).checkStill(LDAP);
        order.verify(repository.session, times(2)).save();
        verify(providers, times(1)).checkAll();
        verify(providers, times(1)).checkStill(any());
        verify(caches, times(1)).forgetMissing(anyBoolean());
    }

    @Test
    public void refusesAnEntryThatChangedAfterTheCheck() throws Exception {
        JCRNodeWrapper ace = repository.ace("ace", "u:gone");
        doAnswer(call -> {
            FakeRepository.property(ace, "j:principal", "u:bob");
            return null;
        }).when(providers).checkStill(LDAP);

        assertEquals(Collections.singletonList("ace NOT_ORPHAN"), delete("ace"));
        assertTrue(repository.contains("ace"));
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

    /** Two sessions for the two lookups, whose nodes must not come from each other, then one for each deletion. */
    @Test
    public void usesASessionForEachLookupAndForEachDeletion() throws Exception {
        repository.ace("a", "u:gone");
        repository.ace("b", "u:gone");

        delete("a", "b");

        verify(repository.template, times(4)).doExecuteWithSystemSession(any());
    }
}
