package org.jahia.modules.usercleanuptool;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import javax.jcr.RepositoryException;

import org.jahia.services.cache.CacheHelper;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRTemplate;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

/** The detection rules of the tool as they are before its migration. */
public class RemovalUtilityTest {

    private FakeRepository repository;
    private JahiaUserManagerService users;
    private JahiaGroupManagerService groups;
    private List<MockedStatic<?>> statics;

    @Before
    public void setUp() throws Exception {
        repository = new FakeRepository();
        users = mock(JahiaUserManagerService.class);
        groups = mock(JahiaGroupManagerService.class);
        MockedStatic<JCRTemplate> templates = mockStatic(JCRTemplate.class);
        templates.when(JCRTemplate::getInstance).thenReturn(repository.template);
        MockedStatic<JahiaUserManagerService> userServices = mockStatic(JahiaUserManagerService.class);
        userServices.when(JahiaUserManagerService::getInstance).thenReturn(users);
        MockedStatic<JahiaGroupManagerService> groupServices = mockStatic(JahiaGroupManagerService.class);
        groupServices.when(JahiaGroupManagerService::getInstance).thenReturn(groups);
        statics = Arrays.asList(templates, userServices, groupServices, mockStatic(CacheHelper.class));
    }

    @After
    public void tearDown() {
        statics.forEach(MockedStatic::close);
    }

    private static List<String> names(List<User> found) {
        return found.stream().map(User::getName).collect(Collectors.toList());
    }

    private List<String> aces() throws RepositoryException {
        return names(RemovalUtility.getUsersFromAces(0));
    }

    private List<String> members() throws RepositoryException {
        return names(RemovalUtility.getMembers(0));
    }

    @Test
    public void listsTheAceOfAMissingUser() throws Exception {
        repository.ace("gone", "u:gone");

        assertEquals(Collections.singletonList("gone"), aces());
    }

    @Test
    public void doesNotListTheAceOfAGlobalUserOrOfAUserOfTheSite() throws Exception {
        repository.ace("global", "u:bob");
        repository.ace("local", "u:alice");
        when(users.userExists("bob")).thenReturn(true);
        when(users.userExists("alice", FakeRepository.SITE)).thenReturn(true);

        assertEquals(Collections.emptyList(), aces());
    }

    @Test
    public void doesNotListTheAcesOfGuestAndRoot() throws Exception {
        repository.ace("guest", "u:guest");
        repository.ace("root", "u:root");
        when(users.userExists("guest")).thenReturn(true);
        when(users.userExists("root")).thenReturn(true);

        assertEquals(Collections.emptyList(), aces());
    }

    @Test
    public void listsTheAceOfAMissingGroup() throws Exception {
        repository.ace("gone", "g:gone");

        assertEquals(Collections.singletonList("gone"), aces());
    }

    @Test
    public void doesNotListTheAceOfAnExistingOrProtectedGroup() throws Exception {
        repository.ace("local", "g:editors");
        repository.ace("global", "g:staff");
        repository.ace("protected", "g:privileged");
        when(groups.groupExists(FakeRepository.SITE, "editors")).thenReturn(true);
        when(groups.groupExists(null, "staff")).thenReturn(true);

        assertEquals(Collections.emptyList(), aces());
    }

    @Test
    public void doesNotListAnAceWithoutPrincipalOrWithAnotherKindOfPrincipal() throws Exception {
        repository.ace("none", null);
        repository.ace("role", "r:owner");

        assertEquals(Collections.emptyList(), aces());
    }

    @Test
    public void doesNotListAnAceThatCannotBeRead() throws Exception {
        JCRNodeWrapper ace = repository.ace("unreadable", "u:gone");
        doThrow(new RepositoryException("unreadable")).when(ace).hasProperty("j:principal");

        assertEquals(Collections.emptyList(), aces());
    }

    @Test
    public void listsAMemberWhoseUserIsMissing() throws Exception {
        repository.member("gone", "missing-user-id");

        assertEquals(Collections.singletonList("gone"), members());
    }

    @Test
    public void doesNotListAMemberThatIsAnExistingUserOrGroup() throws Exception {
        repository.node("user-id", "jnt:user", "/users/bob");
        repository.node("group-id", "jnt:group", "/groups/staff");
        repository.member("bob", "user-id");
        repository.member("staff", "group-id");

        assertEquals(Collections.emptyList(), members());
    }

    @Test
    public void listsAMemberWithoutReference() throws Exception {
        repository.member("invalid", null);

        assertEquals(Collections.singletonList("invalid"), members());
    }

    @Test
    public void readsTheListByPagesOf25() throws Exception {
        for (int i = 0; i < 65; i++) {
            repository.ace("gone-" + i, "u:gone-" + i);
            repository.ace("bob-" + i, "u:bob");
        }
        when(users.userExists("bob")).thenReturn(true);

        assertEquals(25, names(RemovalUtility.getUsersFromAces(0)).size());
        assertEquals("gone-25", names(RemovalUtility.getUsersFromAces(25)).get(0));
        assertEquals(15, names(RemovalUtility.getUsersFromAces(50)).size());
    }

    // The next tests record what the tool lists although the user can exist.

    @Test
    public void wronglyListsAUserWhoseNameContainsThePrefix() throws Exception {
        repository.ace("menu", "u:menu:editor");
        when(users.userExists("menu:editor")).thenReturn(true);

        assertEquals(Collections.singletonList("menu"), aces());
    }

    @Test
    public void wronglyListsAMemberThatCannotBeRead() throws Exception {
        repository.member("unreadable", "user-id");
        doThrow(new RepositoryException("provider failure")).when(repository.session).getNodeByIdentifier("user-id");

        assertEquals(Collections.singletonList("unreadable"), members());
    }

    @Test
    public void removesANodeOfAnyType() throws Exception {
        when(repository.session.nodeExists("/sites/mySite/home")).thenReturn(true);

        RemovalUtility.removeNode(new String[] {"/sites/mySite/home"});

        verify(repository.session).removeItem("/sites/mySite/home");
    }
}
