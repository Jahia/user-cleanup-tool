import {gql} from '@apollo/client';

export const GET_PROVIDERS = gql`
    query UserCleanupProviders {
        userCleanup {
            providers {
                type
                key
                mountPoint
                isAvailable
                state
            }
        }
    }
`;

export const GET_ORPHANS = gql`
    query UserCleanupOrphans($kind: UserCleanupEntryKind!, $offset: Int, $limit: Int) {
        userCleanup {
            orphans(kind: $kind, offset: $offset, limit: $limit) {
                entries {
                    id
                    name
                    path
                    nodeType
                    reference
                }
                nextOffset
            }
        }
    }
`;

export const DELETE_ORPHANS = gql`
    mutation UserCleanupDelete($ids: [String!]!) {
        userCleanup {
            deleteOrphans(ids: $ids) {
                id
                path
                status
            }
        }
    }
`;
