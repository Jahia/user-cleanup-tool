import {createUser, deleteUser, grantRoles} from '@jahia/cypress';
import {DELETE, deleteOrphans, errorsOf, getNodes, getOrphans, ORPHANS, PROVIDERS, Result} from '../support/api';
import {createEntries, deleteEntries, FOLDER_PATH, GROUP_PATH, MANAGER_ROLE, newSecret, VALID_USER} from '../support/entries';

/** The checks of the real server. A refused call must leave the entry in place. */
describe('User Cleanup - security', () => {
    const PAGE = '/jahia/administration/userCleanupTool';
    // This user opens the administration and manages users, but is not a server administrator
    const MANAGER = 'uctManager';
    const managerSecret = newSecret();

    const asRoot = () => {
        cy.apolloClient();
        cy.login();
    };

    const asManager = () => cy.apolloClient({username: MANAGER, password: managerSecret});

    before(() => {
        asRoot();
        createEntries();
        createUser(MANAGER, managerSecret);
        grantRoles('/', [MANAGER_ROLE], MANAGER, 'USER');
    });

    after(() => {
        asRoot();
        deleteUser(MANAGER);
        deleteEntries();
    });

    beforeEach(asRoot);

    describe('a user who is not a server administrator', () => {
        const expectPermissionDenied = (result: Result) => {
            expect(errorsOf(result).map(({message}) => message).join(' ')).to.contain('Permission denied');
        };

        it('cannot read the lists or the providers', () => {
            asManager();
            cy.apollo({query: ORPHANS, variables: {kind: 'ACE'}, errorPolicy: 'all'}).then(expectPermissionDenied);
            cy.apollo({query: PROVIDERS, errorPolicy: 'all'}).then(expectPermissionDenied);
        });

        it('cannot delete an orphan', () => {
            getOrphans('ACE', FOLDER_PATH).then(([orphan]) => {
                asManager();
                cy.apollo({mutation: DELETE, variables: {ids: [orphan.id]}, errorPolicy: 'all'}).then(expectPermissionDenied);
                asRoot();
                getOrphans('ACE', FOLDER_PATH).then(entries => expect(entries.map(({id}) => id)).to.include(orphan.id));
            });
        });

        it('opens the administration, without the page or its menu entry', () => {
            cy.login(MANAGER, managerSecret);
            cy.visit(PAGE, {failOnStatusCode: false});

            // The menu is there, so the page had the time to appear
            cy.contains('Users and roles', {matchCase: false}).should('exist');
            cy.contains('User Cleanup').should('not.exist');
            cy.get('[data-testid^="uct-list-"]').should('not.exist');
        });
    });

    it('refuses a guest', () => {
        cy.clearCookies();
        cy.request({
            method: 'POST',
            url: '/modules/graphql',
            headers: {Origin: Cypress.config('baseUrl')},
            body: {query: 'mutation { userCleanup { deleteOrphans(ids: ["any"]) { status } } }'},
            failOnStatusCode: false
        }).then(({body}) => {
            expect(body?.data?.userCleanup ?? null).to.equal(null);
            expect(JSON.stringify(body)).to.contain('Permission denied');
        });
    });

    describe('a server administrator', () => {
        const expectRefused = (path: string, isChosen: (name: string) => boolean, status: string) => {
            getNodes(path).then(nodes => {
                const node = nodes.find(({name}) => isChosen(name));
                expect(node, 'node of the test data').to.not.equal(undefined);
                deleteOrphans([node.uuid]).then(results => expect(results.map(result => result.status)).to.deep.equal([status]));
                getNodes(path).then(after => expect(after.map(({uuid}) => uuid)).to.include(node.uuid));
            });
        };

        it('cannot delete the permission of an existing user', () => {
            expectRefused(`${FOLDER_PATH}/j:acl`, name => name.includes(VALID_USER), 'NOT_ORPHAN');
        });

        it('cannot delete a node of another type', () => {
            expectRefused(FOLDER_PATH, name => name === '', 'WRONG_TYPE');
            expectRefused(GROUP_PATH, name => name === '', 'WRONG_TYPE');
        });

        it('gets one result for each entry, and a refusal does not stop the others', () => {
            getOrphans('MEMBER', GROUP_PATH).then(([orphan]) => {
                deleteOrphans(['00000000-0000-0000-0000-000000000000', orphan.id]).then(results => {
                    expect(results.map(({status}) => status)).to.deep.equal(['NOT_FOUND', 'DELETED']);
                });
            });
        });

        it('cannot send an empty selection, or an identifier with a line break', () => {
            [[], ['any\nUser root deleted everything']].forEach(ids => {
                cy.apollo({mutation: DELETE, variables: {ids}, errorPolicy: 'all'}).then((result: Result) => {
                    expect(errorsOf(result).map(({extensions}) => extensions?.code)).to.deep.equal(['INVALID_SELECTION']);
                });
            });
        });
    });
});
