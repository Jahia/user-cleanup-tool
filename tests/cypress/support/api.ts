import gql from 'graphql-tag';

export type Kind = 'ACE' | 'MEMBER';
export type Entry = {id: string; name: string; path: string; reference: string | null};
export type DeletionResult = {id: string; path: string | null; status: string};
type GqlError = {message: string; extensions?: {code?: string}};
export type Result = {data?: {userCleanup?: Record<string, unknown>}; errors?: GqlError[]; graphQLErrors?: GqlError[]};

export const ORPHANS = gql`query ($kind: UserCleanupEntryKind!) {
    userCleanup { orphans(kind: $kind, limit: 100) { entries { id name path reference } hasMore } }
}`;
export const PROVIDERS = gql`query { userCleanup { providers { key isAvailable } } }`;
export const DELETE = gql`mutation ($ids: [String!]!) { userCleanup { deleteOrphans(ids: $ids) { id path status } } }`;
const CHILDREN = gql`query ($path: String!) {
    jcr { nodeByPath(path: $path) { uuid children { nodes { uuid name } } } }
}`;

export const errorsOf = (result: Result): GqlError[] => result.graphQLErrors ?? result.errors ?? [];

/** The orphans of the test data, among those that the server can have. */
export const getOrphans = (kind: Kind, under: string): Cypress.Chainable<Entry[]> =>
    cy.apollo({query: ORPHANS, variables: {kind}, fetchPolicy: 'network-only'})
        .then(result => (result.data.userCleanup.orphans.entries as Entry[]).filter(({path}) => path.startsWith(`${under}/`)));

export const deleteOrphans = (ids: string[]): Cypress.Chainable<DeletionResult[]> =>
    cy.apollo({mutation: DELETE, variables: {ids}}).then(result => result.data.userCleanup.deleteOrphans);

export type JcrNode = {uuid: string; name: string};

/** The node of this path, with an empty name, then its children. */
export const getNodes = (path: string): Cypress.Chainable<JcrNode[]> =>
    cy.apollo({query: CHILDREN, variables: {path}, fetchPolicy: 'network-only'}).then(result => {
        const node = result.data.jcr.nodeByPath;
        const nodes: JcrNode[] = [{uuid: node.uuid, name: ''}, ...node.children.nodes];
        return nodes;
    });
