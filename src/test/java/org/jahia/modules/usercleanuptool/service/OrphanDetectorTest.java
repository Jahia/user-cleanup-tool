package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import javax.jcr.ItemNotFoundException;
import javax.jcr.PathNotFoundException;
import javax.jcr.RepositoryException;
import javax.jcr.UnsupportedRepositoryOperationException;

import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.junit.Before;
import org.junit.Test;

public class OrphanDetectorTest {

    private FakeRepository repository;
    private JahiaUserManagerService users;
    private JahiaGroupManagerService groups;
    private OrphanDetector detector;

    @Before
    public void setUp() throws Exception {
        repository = new FakeRepository();
        users = mock(JahiaUserManagerService.class);
        when(users.getRootUserName()).thenReturn("root");
        groups = mock(JahiaGroupManagerService.class);
        detector = new OrphanDetector(users, groups);
    }

    private boolean isOrphanAce(String principal) throws RepositoryException {
        return detector.isOrphan(EntryKind.ACE, repository.ace("ace", principal));
    }

    private boolean isOrphanMember(String target) throws RepositoryException {
        return detector.isOrphan(EntryKind.MEMBER, repository.member("member", target));
    }

    // Access control entries

    @Test
    public void reportsTheAceOfAMissingUser() throws Exception {
        assertTrue(isOrphanAce("u:gone"));
    }

    @Test
    public void keepsTheAceOfAGlobalUser() throws Exception {
        when(users.userExists("bob")).thenReturn(true);

        assertFalse(isOrphanAce("u:bob"));
    }

    @Test
    public void keepsTheAceOfAUserOfTheSite() throws Exception {
        when(users.userExists("alice", FakeRepository.SITE)).thenReturn(true);

        assertFalse(isOrphanAce("u:alice"));
    }

    @Test
    public void keepsTheAceOfAUserWhoseNameContainsAPrefix() throws Exception {
        when(users.userExists("menu:editor")).thenReturn(true);
        when(groups.groupExists(null, "blog:editors")).thenReturn(true);

        assertFalse(isOrphanAce("u:menu:editor"));
        assertFalse(isOrphanAce("g:blog:editors"));
    }

    @Test
    public void keepsTheAcesOfGuestAndRootEvenWhenTheLookupFindsNobody() throws Exception {
        assertFalse(isOrphanAce("u:guest"));
        assertFalse(isOrphanAce("u:root"));
    }

    @Test
    public void keepsTheAceOfARenamedRoot() throws Exception {
        when(users.getRootUserName()).thenReturn("superuser");

        assertFalse(isOrphanAce("u:superuser"));
    }

    @Test
    public void reportsTheAceOfAMissingGroup() throws Exception {
        assertTrue(isOrphanAce("g:gone"));
    }

    @Test
    public void keepsTheAceOfAGroupOfTheSiteOrOfTheServer() throws Exception {
        when(groups.groupExists(FakeRepository.SITE, "editors")).thenReturn(true);
        when(groups.groupExists(null, "staff")).thenReturn(true);

        assertFalse(isOrphanAce("g:editors"));
        assertFalse(isOrphanAce("g:staff"));
    }

    @Test
    public void keepsTheAcesOfTheProtectedGroups() throws Exception {
        for (String group : JahiaGroupManagerService.PROTECTED_GROUPS) {
            assertFalse(group, isOrphanAce("g:" + group));
        }
    }

    @Test
    public void keepsAnAceWithoutPrincipalOrWithAnotherKindOfPrincipal() throws Exception {
        assertFalse(isOrphanAce(null));
        assertFalse(isOrphanAce("r:owner"));
    }

    @Test
    public void checksTheServerOnlyWhenTheAceBelongsToNoSite() throws Exception {
        JCRNodeWrapper ace = repository.ace("gone", "u:gone");
        doReturn(null).when(ace).getResolveSite();
        JCRNodeWrapper known = repository.ace("known", "g:staff");
        doReturn(null).when(known).getResolveSite();
        when(groups.groupExists(null, "staff")).thenReturn(true);

        assertTrue(detector.isOrphan(EntryKind.ACE, ace));
        assertFalse(detector.isOrphan(EntryKind.ACE, known));
    }

    @Test
    public void keepsAnAceThatCannotBeChecked() throws Exception {
        JCRNodeWrapper ace = repository.ace("ace", "u:gone");
        doThrow(new RepositoryException("unreadable")).when(ace).hasProperty("j:principal");
        assertFalse(detector.isOrphan(EntryKind.ACE, ace));

        when(users.userExists(anyString())).thenThrow(new IllegalStateException("cache failure"));
        assertFalse(isOrphanAce("u:gone"));
    }

    // Group members

    @Test
    public void reportsAMemberWhoseUserIsMissing() throws Exception {
        assertTrue(isOrphanMember("missing-id"));
    }

    @Test
    public void reportsAMemberWithoutReference() throws Exception {
        assertTrue(isOrphanMember(null));
        assertTrue(isOrphanMember(""));
    }

    @Test
    public void keepsAMemberThatIsAnExistingUserOrGroup() throws Exception {
        repository.node("user-id", "jnt:user", "/users/bob");
        repository.node("group-id", "jnt:group", "/groups/staff");

        assertFalse(isOrphanMember("user-id"));
        assertFalse(isOrphanMember("group-id"));
    }

    @Test
    public void keepsAMemberThatCannotBeChecked() throws Exception {
        doThrow(new RepositoryException("failure")).when(repository.session).getNodeByIdentifier("user-id");

        assertFalse(isOrphanMember("user-id"));
    }

    @Test
    public void keepsAMemberWhenAProviderFailed() throws Exception {
        doThrow(new ItemNotFoundException("user-id", new RepositoryException("LDAP is down")))
                .when(repository.session).getNodeByIdentifier("user-id");

        assertFalse(isOrphanMember("user-id"));
    }

    @Test
    public void reportsAMemberThatNoProviderKnows() throws Exception {
        for (RepositoryException cause : new RepositoryException[] {
            new UnsupportedRepositoryOperationException(), new PathNotFoundException(), new ItemNotFoundException()}) {
            doThrow(new ItemNotFoundException("gone-id", cause)).when(repository.session).getNodeByIdentifier("gone-id");

            assertTrue(cause.toString(), isOrphanMember("gone-id"));
        }
    }
}
