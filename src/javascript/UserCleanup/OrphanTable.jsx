import PropTypes from 'prop-types';
import {useTranslation} from 'react-i18next';
import {Table, TableBody, TableBodyCell, TableHead, TableHeadCell, TableRow} from '@jahia/moonstone';
import styles from './UserCleanup.module.scss';

// The target of 44 pixels, and the padding of the cell on both sides
const SELECT_WIDTH = '76px';

/** The entries of one page. An access control entry names its principal, a member has the name of its user. */
export const OrphanTable = ({kind, entries, selected, labelledBy, isDisabled, onSelect}) => {
    const {t} = useTranslation('user-cleanup-tool');
    const isAllSelected = selected.length === entries.length;
    const toggle = id => onSelect(selected.includes(id) ? selected.filter(other => other !== id) : [...selected, id]);
    const setPartlySelected = input => {
        if (input) {
            input.indeterminate = selected.length > 0 && !isAllSelected;
        }
    };

    return (
        <div className={styles.uct_tableScroll} role="group" aria-labelledby={labelledBy} tabIndex={0}>
            <Table aria-labelledby={labelledBy} className={styles.uct_table}>
                <TableHead>
                    <TableRow>
                        <TableHeadCell scope="col" width={SELECT_WIDTH}>
                            <label className={styles.uct_checkboxLabel}>
                                <input
                                    ref={setPartlySelected}
                                    type="checkbox"
                                    className={styles.uct_checkbox}
                                    data-testid={`uct-select-all-${kind}`}
                                    aria-label={t('orphans.selectAll')}
                                    checked={isAllSelected}
                                    disabled={isDisabled}
                                    onChange={() => onSelect(isAllSelected ? [] : entries.map(({id}) => id))}
                                />
                            </label>
                        </TableHeadCell>
                        <TableHeadCell scope="col">{t(`orphans.${kind}.name`)}</TableHeadCell>
                        <TableHeadCell scope="col">{t('orphans.path')}</TableHeadCell>
                        <TableHeadCell scope="col" width="160px">{t('orphans.nodeType')}</TableHeadCell>
                    </TableRow>
                </TableHead>
                <TableBody>
                    {entries.map(({id, name, path, nodeType, reference}) => (
                        <TableRow key={id} className={styles.uct_row}>
                            <TableBodyCell width={SELECT_WIDTH}>
                                <label className={styles.uct_checkboxLabel}>
                                    <input
                                        type="checkbox"
                                        className={styles.uct_checkbox}
                                        aria-label={t('orphans.select', {path})}
                                        checked={selected.includes(id)}
                                        disabled={isDisabled}
                                        onChange={() => toggle(id)}
                                    />
                                </label>
                            </TableBodyCell>
                            <TableBodyCell><span className={styles.uct_breakable}>{kind === 'ACE' ? reference : name}</span></TableBodyCell>
                            <TableBodyCell><span className={styles.uct_breakable}>{path}</span></TableBodyCell>
                            <TableBodyCell width="160px">{nodeType}</TableBodyCell>
                        </TableRow>
                    ))}
                </TableBody>
            </Table>
        </div>
    );
};

OrphanTable.propTypes = {
    kind: PropTypes.oneOf(['ACE', 'MEMBER']).isRequired,
    entries: PropTypes.arrayOf(PropTypes.shape({
        id: PropTypes.string.isRequired,
        name: PropTypes.string.isRequired,
        path: PropTypes.string.isRequired,
        nodeType: PropTypes.string.isRequired,
        reference: PropTypes.string
    })).isRequired,
    selected: PropTypes.arrayOf(PropTypes.string).isRequired,
    labelledBy: PropTypes.string.isRequired,
    isDisabled: PropTypes.bool.isRequired,
    onSelect: PropTypes.func.isRequired
};
