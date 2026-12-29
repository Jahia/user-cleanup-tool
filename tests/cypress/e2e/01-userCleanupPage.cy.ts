import {deleteOrphans, DeletionResult, getNodes, getOrphans} from '../support/api';
import {createEntries, deleteEntries, FOLDER_PATH, GROUP_PATH, missingUser, VALID_USER} from '../support/entries';

// The module is deliberately not enabled on any site: a server administration page must not need it.
describe('User Cleanup - administration page', () => {
    const PAGE = '/jahia/administration/userCleanupTool';

    const visitPage = () => {
        cy.visit(PAGE);
        cy.contains('h1', 'User Cleanup').should('be.visible');
    };

    const list = (kind: string) => cy.get(`[data-testid="uct-list-${kind}"]`);
    const row = (kind: string, name: string) => list(kind).contains('tr', name);
    const select = (kind: string, name: string) => row(kind, name).find('input[type="checkbox"]').check();
    const openConfirmation = (kind: string) => {
        cy.get(`[data-testid="uct-delete-${kind}"]`).scrollIntoView();
        cy.get(`[data-testid="uct-delete-${kind}"]`).click();
        return cy.get('[role="dialog"]').should('be.visible');
    };

    beforeEach(() => {
        cy.apolloClient();
        cy.login();
        createEntries();
    });

    afterEach(() => {
        cy.apolloClient();
        cy.login();
        deleteEntries();
    });

    it('lists the entries of missing users, and not those of an existing user', () => {
        visitPage();

        [1, 2, 3].forEach(index => row('ACE', `u:${missingUser(index)}`).should('contain', FOLDER_PATH));
        [1, 2].forEach(index => row('MEMBER', missingUser(index)).should('contain', GROUP_PATH));
        cy.contains('td', VALID_USER).should('not.exist');
        cy.get('[data-testid="uct-delete-ACE"]').should('be.disabled');
    });

    it('deletes nothing when the confirmation is cancelled', () => {
        visitPage();
        select('ACE', `u:${missingUser(1)}`);

        openConfirmation('ACE').should('contain', '1 permission will be deleted');
        cy.focused().should('contain', 'Cancel');
        cy.get('[role="dialog"]').contains('button', 'Cancel').click();

        cy.get('[role="dialog"]').should('not.exist');
        getOrphans('ACE', FOLDER_PATH).should('have.length', 3);
    });

    it('deletes one permission, and leaves the others', () => {
        visitPage();
        select('ACE', `u:${missingUser(1)}`);

        openConfirmation('ACE');
        cy.get('[data-testid="uct-confirm"]').should('contain', 'Delete 1 entry');
        cy.get('[data-testid="uct-confirm"]').click();

        list('ACE').find('[role="status"]').should('contain', '1 entry deleted.');
        list('ACE').contains('td', `u:${missingUser(1)}`).should('not.exist');
        row('ACE', `u:${missingUser(2)}`).should('exist');
        getOrphans('ACE', FOLDER_PATH).then(entries => {
            expect(entries.map(({reference}) => reference)).to.have.members([`u:${missingUser(2)}`, `u:${missingUser(3)}`]);
        });
        getNodes(`${FOLDER_PATH}/j:acl`).then(nodes => {
            expect(nodes.filter(({name}) => name.includes(VALID_USER)), 'permission of the existing user').to.have.length(1);
        });
    });

    it('deletes several members, and leaves the existing user in the group', () => {
        visitPage();
        select('MEMBER', missingUser(1));
        select('MEMBER', missingUser(2));

        openConfirmation('MEMBER').should('contain', '2 group memberships will be deleted');
        cy.get('[data-testid="uct-confirm"]').click();

        list('MEMBER').find('[role="status"]').should('contain', '2 entries deleted.');
        getOrphans('MEMBER', GROUP_PATH).should('have.length', 0);
        cy.apollo({queryFile: 'graphql/membersOf.graphql', variables: {path: GROUP_PATH}, fetchPolicy: 'network-only'})
            .its('data.jcr.nodeByPath.descendants.nodes')
            .should('have.length', 1);
        getOrphans('ACE', FOLDER_PATH).should('have.length', 3);
    });

    describe('with an LDAP configuration that has no running provider', () => {
        const expectAllRefused = (results: DeletionResult[]) => {
            expect(results).to.have.length(3);
            results.forEach(({status}) => expect(status).to.equal('PROVIDER_UNAVAILABLE'));
        };

        afterEach(() => cy.executeGroovy('groovy/deleteLdapConfiguration.groovy'));

        it('lists and deletes nothing, and names the configuration', () => {
            getOrphans('ACE', FOLDER_PATH).then(entries => {
                cy.executeGroovy('groovy/createLdapConfiguration.groovy');
                visitPage();

                cy.get('[data-testid="uct-blocked"]').should('contain', 'An external provider is unavailable.');
                cy.contains('tr', 'org.jahia.services.usermanager.ldap').should('contain', 'Start the LDAP module');
                ['ACE', 'MEMBER'].forEach(kind => list(kind).find('table').should('not.exist'));

                deleteOrphans(entries.map(({id}) => id)).then(expectAllRefused);

                cy.executeGroovy('groovy/deleteLdapConfiguration.groovy');
                cy.get('[data-testid="uct-check-again"]').click();
                row('ACE', `u:${missingUser(1)}`).should('exist');
                getOrphans('ACE', FOLDER_PATH).should('have.length', entries.length);
            });
        });
    });

    describe('with an external provider', () => {
        type Operation = {operationName?: string};
        const asList = <T>(body: T | T[]): T[] => (Array.isArray(body) ? body : [body]);
        let state: string;

        // The harness has no directory, so the answer about the providers is replaced. The rest comes from the server.
        beforeEach(() => {
            state = 'AVAILABLE';
            // The page can send several operations in one request, so the others keep their real answer
            cy.intercept('POST', '**/modules/graphql', req => {
                const index = asList<Operation>(req.body).findIndex(operation => operation?.operationName === 'UserCleanupProviders');
                if (index >= 0) {
                    req.continue(res => {
                        asList<{data: unknown}>(res.body)[index].data = {userCleanup: {
                            providers: [{
                                type: 'USER',
                                key: 'ldap.users',
                                mountPoint: '/users/providers/ldap',
                                isAvailable: state === 'AVAILABLE',
                                state,
                                __typename: 'UserCleanupProvider'
                            }],
                            __typename: 'UserCleanupQuery'
                        }};
                    });
                }
            });
        });

        const expectBlocked = () => {
            cy.get('[data-testid="uct-blocked"]').should('contain', 'An external provider is unavailable.');
            cy.contains('tr', '/users/providers/ldap').should('contain', 'registered, but not mounted');
            cy.get('[data-testid="uct-no-provider"]').should('not.exist');
            ['ACE', 'MEMBER'].forEach(kind => {
                list(kind).should('contain', 'The entries are not listed');
                list(kind).find('table').should('not.exist');
            });
        };

        it('lists nothing while it is not mounted', () => {
            cy.then(() => {
                state = 'NOT_MOUNTED';
            });
            visitPage();

            expectBlocked();
        });

        it('opens no confirmation when it stops while the page is open', () => {
            visitPage();
            select('ACE', `u:${missingUser(1)}`);
            cy.then(() => {
                state = 'NOT_MOUNTED';
            });
            cy.get('[data-testid="uct-delete-ACE"]').click();

            expectBlocked();
            cy.get('[role="dialog"]').should('not.exist');
            getOrphans('ACE', FOLDER_PATH).should('have.length', 3);
        });
    });
});
