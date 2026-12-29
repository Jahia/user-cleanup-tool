import {registry} from '@jahia/ui-extender';
import i18next from 'i18next';
import register from './UserCleanup/register';

export default function init() {
    registry.add('callback', 'user-cleanup-tool', {
        targets: ['jahiaApp-init:50'],
        callback: async () => {
            await i18next.loadNamespaces('user-cleanup-tool');
            register();
        }
    });
}
