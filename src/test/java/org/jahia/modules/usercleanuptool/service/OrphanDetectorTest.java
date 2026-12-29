package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;

import javax.jcr.PathNotFoundException;
import javax.jcr.RepositoryException;

import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.decorator.JCRSiteNode;
import org.jahia.services.sites.JahiaSitesService;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.jahia.services.usermanager.JahiaUserSplittingRule;
import org.junit.Before;
import org.junit.Test;

public class OrphanDetectorTest {

    private FakeRepository repository;
    private JahiaUserManagerService users;
    private JahiaGroupManagerService groups;
    private JahiaSitesService sites;
    private OrphanDetector detector;

    @Before
    public void setUp() throws Exception {
        repository = new FakeRepository();
        users = mock(JahiaUserManagerService.class);
        when(users.getRootUserName()).thenReturn("root");
        groups = mock(JahiaGroupManagerService.class);
        JahiaUserSplittingRule splittingRule = mock(JahiaUserSplittingRule.class);
        when(splittingRule.getRelativePathForUsername(anyString())).thenAnswer(call -> "/aa/bb/cc/" + call.getArgument(0));
        when(users.getUserSplittingRule()).thenReturn(splittingRule);
        sites = mock(JahiaSitesService.class);
        detector = new OrphanDetector(users, groups, sites, new InternalNodes(repository.template));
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

    /** The access check uses systemsite for each path outside /sites/, also for the paths of a module. */
    @Test
    public void checksSystemsiteForAnEntryOutsideTheSites() throws Exception {
        JCRSiteNode module = mock(JCRSiteNode.class);
        when(module.getSiteKey()).thenReturn("my-module");
        when(users.userExists("alice", "systemsite")).thenReturn(true);
        when(groups.groupExists("systemsite", "translators")).thenReturn(true);

        for (String path : new String[] {"/modules/my-module/1.0/templates/j:acl/ace", "/settings/j:acl/ace"}) {
            for (String principal : new String[] {"u:alice", "g:translators"}) {
                JCRNodeWrapper ace = repository.node("ace", "jnt:ace", path);
                doReturn(path.startsWith("/modules/") ? module : null).when(ace).getResolveSite();
                FakeRepository.property(ace, "j:principal", principal);

                assertFalse(path + " " + principal, detector.isOrphan(EntryKind.ACE, ace));
            }
        }
    }

    /** Every site inherits these entries, and the access check then looks for the principal in the site of the content. */
    @Test
    public void checksEverySiteForAnEntryOfTheRootOrOfTheSitesFolder() throws Exception {
        when(sites.getSitesNames()).thenReturn(Arrays.asList("systemsite", FakeRepository.SITE, "other"));
        when(users.userExists("alice", "other")).thenReturn(true);
        doReturn(mock(JCRNodeWrapper.class)).when(repository.session).getNode("/sites/other/groups/translators");

        for (String path : new String[] {"/j:acl/ace", "/sites/j:acl/ace"}) {
            for (String principal : new String[] {"u:alice", "g:translators"}) {
                JCRNodeWrapper ace = repository.node("ace", "jnt:ace", path);
                FakeRepository.property(ace, "j:principal", principal);

                assertFalse(path + " " + principal, detector.isOrphan(EntryKind.ACE, ace));
            }
        }
    }

    @Test
    public void reportsAMissingUserOutsideTheSites() throws Exception {
        JCRNodeWrapper ace = repository.node("ace", "jnt:ace", "/j:acl/ace");
        FakeRepository.property(ace, "j:principal", "u:gone");

        assertTrue(detector.isOrphan(EntryKind.ACE, ace));
    }

    /** The lookups are queries: a stale index or an error of the repository gives "missing" for a node that exists. */
    @Test
    public void keepsAPrincipalWhoseNodeExistsAlthoughTheLookupFindsNobody() throws Exception {
        String[][] nodes = {
            {"u:bob", "/users/aa/bb/cc/bob"}, {"u:bob", "/sites/mySite/users/aa/bb/cc/bob"},
            {"g:staff", "/groups/staff"}, {"g:staff", "/sites/mySite/groups/staff"}};
        for (String[] node : nodes) {
            for (JCRSessionWrapper session : new JCRSessionWrapper[] {repository.session, repository.liveSession}) {
                doReturn(mock(JCRNodeWrapper.class)).when(session).getNode(node[1]);
                assertFalse(node[1], isOrphanAce(node[0]));

                doThrow(new RepositoryException("unreadable")).when(session).getNode(node[1]);
                assertFalse(node[1], isOrphanAce(node[0]));

                doThrow(new PathNotFoundException()).when(session).getNode(node[1]);
                assertTrue(node[1], isOrphanAce(node[0]));
            }
        }
    }

    @Test
    public void keepsTheAcesOfTheSiteAdministrators() throws Exception {
        assertFalse(isOrphanAce("g:site-administrators"));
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
    public void keepsAMemberThatExistsInLiveOrCannotBeCheckedThere() throws Exception {
        doReturn(mock(JCRNodeWrapper.class)).when(repository.liveSession).getNodeByIdentifier("user-id");
        assertFalse(isOrphanMember("user-id"));

        doThrow(new RepositoryException("unreadable")).when(repository.liveSession).getNodeByIdentifier("user-id");
        assertFalse(isOrphanMember("user-id"));
    }
}
