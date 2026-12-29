import PropTypes from 'prop-types';
import {useTranslation} from 'react-i18next';
import {Table, TableBody, TableBodyCell, TableHead, TableHeadCell, TableRow} from '@jahia/moonstone';
import {stateKey} from './messageKeys';
import styles from './UserCleanup.module.scss';

export const ProvidersTable = ({providers, labelledBy}) => {
    const {t} = useTranslation('user-cleanup-tool');
    return (
        <div className={styles.uct_tableScroll} role="group" aria-labelledby={labelledBy} tabIndex={0}>
            <Table aria-labelledby={labelledBy} className={styles.uct_table}>
                <TableHead>
                    <TableRow>
                        <TableHeadCell scope="col">{t('providers.key')}</TableHeadCell>
                        <TableHeadCell scope="col">{t('providers.type')}</TableHeadCell>
                        <TableHeadCell scope="col">{t('providers.mountPoint')}</TableHeadCell>
                        <TableHeadCell scope="col">{t('providers.status')}</TableHeadCell>
                    </TableRow>
                </TableHead>
                <TableBody>
                    {providers.map(({type, key, mountPoint, state}) => (
                        <TableRow key={`${type}-${key}-${mountPoint}`} className={styles.uct_row}>
                            <TableBodyCell><span className={styles.uct_breakable}>{key}</span></TableBodyCell>
                            <TableBodyCell>{t(`providers.types.${type}`)}</TableBodyCell>
                            <TableBodyCell><span className={styles.uct_breakable}>{mountPoint ?? t('providers.noMountPoint')}</span></TableBodyCell>
                            <TableBodyCell><span className={styles.uct_breakable}>{t(stateKey(state))}</span></TableBodyCell>
                        </TableRow>
                    ))}
                </TableBody>
            </Table>
        </div>
    );
};

ProvidersTable.propTypes = {
    providers: PropTypes.arrayOf(PropTypes.shape({
        type: PropTypes.string.isRequired,
        key: PropTypes.string.isRequired,
        mountPoint: PropTypes.string,
        state: PropTypes.string.isRequired
    })).isRequired,
    labelledBy: PropTypes.string.isRequired
};
