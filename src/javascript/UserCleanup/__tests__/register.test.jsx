import {render, screen} from '@testing-library/react';
import {registry} from '@jahia/ui-extender';
import register from '../register';

describe('register', () => {
    it('adds the page to the users and roles of the server administration, for server administrators only', () => {
        register();

        const [type, key, route] = registry.add.mock.calls[0];
        expect([type, key]).toEqual(['adminRoute', 'userCleanupTool']);
        expect(route).toMatchObject({
            targets: ['administration-server-usersAndRoles:30'],
            requiredPermission: 'admin',
            label: 'user-cleanup-tool:label',
            isSelectable: true
        });
        expect(route.render).toBeTypeOf('function');
        render(route.icon);
        expect(screen.getByTestId('icon-group')).toBeInTheDocument();
    });
});
