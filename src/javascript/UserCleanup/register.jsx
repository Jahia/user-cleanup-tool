import {registry} from '@jahia/ui-extender';
import {Group} from '@jahia/moonstone';
import {UserCleanupAdmin} from './UserCleanup';

export default function register() {
    registry.add('adminRoute', 'userCleanupTool', {
        targets: ['administration-server-usersAndRoles:30'],
        requiredPermission: 'admin',
        icon: <Group/>,
        label: 'user-cleanup-tool:label',
        isSelectable: true,
        render: () => <UserCleanupAdmin/>
    });
}
