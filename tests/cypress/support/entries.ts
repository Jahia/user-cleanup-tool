import {createUser, deleteUser} from '@jahia/cypress';

/** The test data: permissions and group members of one user that exists, and of users that never existed. */
const VALUES = {
    VALID_USER: 'uctValidUser',
    MISSING_USER: 'uct-missing',
    FOLDER_NAME: 'uct-folder',
    GROUP_NAME: 'uctGroup',
    ROLE_NAME: 'uct-user-manager'
};

export const VALID_USER = VALUES.VALID_USER;
export const MANAGER_ROLE = VALUES.ROLE_NAME;
export const FOLDER_PATH = `/sites/systemsite/contents/${VALUES.FOLDER_NAME}`;
export const GROUP_PATH = `/groups/${VALUES.GROUP_NAME}`;
export const missingUser = (index: number): string => `${VALUES.MISSING_USER}-${index}`;
export const newSecret = (): string => `Uct-${Cypress._.random(1e9, 1e10)}`;

export const createEntries = (): void => {
    cy.executeGroovy('groovy/deleteEntries.groovy', VALUES);
    createUser(VALID_USER, newSecret());
    cy.executeGroovy('groovy/createEntries.groovy', VALUES);
};

export const deleteEntries = (): void => {
    cy.executeGroovy('groovy/deleteEntries.groovy', VALUES);
    deleteUser(VALID_USER);
};
