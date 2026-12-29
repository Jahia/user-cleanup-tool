import {vi} from 'vitest';
import {act, fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {axe} from 'jest-axe';
import {useMutation, useQuery} from '@apollo/client';
import {OrphanList} from '../OrphanList';

const ace = id => ({id, name: `name-${id}`, path: `/sites/a/j:acl/${id}`, nodeType: 'jnt:ace', reference: `u:${id}`});
const graphQLError = code => Object.assign(new Error('refused'), {graphQLErrors: [{extensions: code ? {code} : undefined}]});

describe('OrphanList', () => {
    let deleteOrphans;
    let refetch;
    let checkProviders;
    let pages;

    beforeEach(() => {
        checkProviders = vi.fn(() => Promise.resolve(true));
        pages = {0: {entries: [ace('a'), ace('b'), ace('c')], nextOffset: null}};
        refetch = vi.fn(() => Promise.resolve());
        useQuery.mockImplementation((document, {variables, skip}) => ({
            loading: false,
            refetch,
            data: skip ? undefined : {userCleanup: {orphans: pages[variables.offset]}}
        }));
        deleteOrphans = vi.fn(({variables}) => Promise.resolve({
            data: {userCleanup: {deleteOrphans: variables.ids.map(id => ({id, path: `/path/${id}`, status: 'DELETED'}))}}
        }));
        useMutation.mockReturnValue([deleteOrphans, {loading: false}]);
        vi.spyOn(console, 'error').mockImplementation(() => {});
    });

    afterEach(() => {
        vi.restoreAllMocks();
    });

    const renderList = (props = {}) => render(<OrphanList kind="ACE" isBlocked={false} checkProviders={checkProviders} {...props}/>);
    const openConfirmation = async () => {
        fireEvent.click(deleteButton());
        await screen.findByRole('dialog');
    };

    const checkbox = id => screen.getByRole('checkbox', {name: `orphans.select {path=/sites/a/j:acl/${id}}`});
    const selectAll = () => screen.getByRole('checkbox', {name: 'orphans.selectAll'});
    const deleteButton = () => screen.getByTestId('uct-delete-ACE');
    const confirm = () => fireEvent.click(within(screen.getByRole('dialog')).getByTestId('uct-confirm'));

    it('shows the principal, the path and the type of each permission, without accessibility violation', async () => {
        const {container} = renderList();

        expect(screen.getAllByRole('row')).toHaveLength(4);
        expect(screen.getByRole('table', {name: 'orphans.ACE.title'})).toHaveTextContent('u:a/sites/a/j:acl/ajnt:ace');
        expect(deleteButton()).toBeDisabled();
        expect(await axe(container)).toHaveNoViolations();
    });

    it('shows the name of a member, as its reference is an identifier', () => {
        renderList({kind: 'MEMBER'});

        expect(screen.getByRole('cell', {name: 'name-a'})).toBeInTheDocument();
        expect(screen.queryByText('u:a')).not.toBeInTheDocument();
    });

    it('says that the list is empty', () => {
        pages = {0: {entries: [], nextOffset: null}};

        renderList();

        expect(screen.getByTestId('uct-empty-ACE')).toBeInTheDocument();
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
    });

    it('confirms with the number of entries, with Cancel focused, before it deletes', async () => {
        renderList();

        fireEvent.click(checkbox('a'));
        fireEvent.click(checkbox('c'));
        expect(selectAll().indeterminate).toBe(true);
        expect(deleteButton()).toHaveTextContent('orphans.delete {count=2}');
        expect(deleteButton()).toHaveAttribute('data-color', 'danger');
        await openConfirmation();

        const dialog = screen.getByRole('dialog');
        expect(dialog).toHaveAccessibleDescription('confirm.ACE.other {count=2} confirm.providers');
        expect(within(dialog).getByRole('button', {name: 'confirm.cancel'})).toHaveFocus();
        expect(within(dialog).getByTestId('uct-confirm')).toHaveAttribute('data-color', 'danger');
        expect(deleteOrphans).not.toHaveBeenCalled();
        expect(await axe(dialog)).toHaveNoViolations();
    });

    it('deletes nothing when the user cancels, by the button or by Escape, and keeps the selection', async () => {
        renderList();
        fireEvent.click(checkbox('a'));

        await openConfirmation();
        fireEvent.click(screen.getByRole('button', {name: 'confirm.cancel'}));
        await openConfirmation();
        fireEvent.keyDown(screen.getByRole('dialog'), {key: 'Escape'});

        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
        expect(checkbox('a')).toBeChecked();
        expect(deleteOrphans).not.toHaveBeenCalled();
    });

    it('deletes only the selected entries, announces the number, and reads the list again', async () => {
        renderList();

        fireEvent.click(checkbox('a'));
        fireEvent.click(checkbox('b'));
        fireEvent.click(checkbox('a'));
        await openConfirmation();
        confirm();

        await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('result.deleted.one {count=1}'));
        expect(deleteOrphans).toHaveBeenCalledExactlyOnceWith({variables: {ids: ['b']}});
        expect(refetch).toHaveBeenCalledOnce();
        expect(screen.getByRole('alert')).toBeEmptyDOMElement();
        expect(deleteButton()).toBeDisabled();
        expect(screen.getByRole('region')).toHaveFocus();
    });

    it('selects and clears the whole page', () => {
        renderList();

        fireEvent.click(selectAll());
        expect(deleteButton()).toHaveTextContent('{count=3}');
        fireEvent.click(selectAll());

        expect(deleteButton()).toHaveTextContent('{count=0}');
    });

    it('says why each entry was refused, next to what was deleted', async () => {
        deleteOrphans.mockResolvedValue({data: {userCleanup: {deleteOrphans: [
            {id: 'a', path: '/path/a', status: 'DELETED'},
            {id: 'b', path: '/path/b', status: 'NOT_ORPHAN'},
            {id: 'c', path: null, status: 'NOT_FOUND'},
            {id: 'd', path: '/path/d', status: 'SOMETHING_NEW'}
        ]}}});
        renderList();

        fireEvent.click(selectAll());
        await openConfirmation();
        confirm();

        await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('result.refused.other {count=3}'));
        expect(screen.getAllByRole('listitem').map(item => item.textContent)).toEqual(
            ['/path/b refusal.NOT_ORPHAN', 'c refusal.NOT_FOUND', '/path/d refusal.FAILED']);
        expect(screen.getByRole('status')).toHaveTextContent('result.deleted.one {count=1}');
    });

    it.each([['INVALID_SELECTION', 'error.INVALID_SELECTION'], [undefined, 'error.DELETE_FAILED']])('shows the failure %s of a deletion, and no success', async (code, key) => {
        deleteOrphans.mockRejectedValue(graphQLError(code));
        renderList();

        fireEvent.click(checkbox('a'));
        await openConfirmation();
        confirm();

        await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent(key));
        expect(screen.getByRole('status')).toBeEmptyDOMElement();
    });

    it.each([['PROVIDER_UNAVAILABLE', 'error.PROVIDER_UNAVAILABLE'], [undefined, 'error.LOAD_FAILED']])('shows the reading error %s', (code, key) => {
        useQuery.mockReturnValue({loading: false, error: graphQLError(code), refetch});

        renderList();

        expect(screen.getByRole('alert')).toHaveTextContent(key);
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
    });

    it('goes on from the position that the server gives, checks the providers, and keeps no selection that is not visible', () => {
        pages = {0: {entries: [ace('a')], nextOffset: 60}, 60: {entries: [ace('z')], nextOffset: null}};
        renderList();
        expect(screen.getByTestId('uct-previous-ACE')).toBeDisabled();
        expect(screen.getByTestId('uct-incomplete-ACE')).toHaveTextContent('orphans.incomplete {checked=60}');
        fireEvent.click(checkbox('a'));

        fireEvent.click(screen.getByTestId('uct-next-ACE'));

        expect(checkProviders).toHaveBeenCalledOnce();
        expect(checkbox('z')).not.toBeChecked();
        expect(deleteButton()).toHaveTextContent('{count=0}');
        expect(screen.getByText('orphans.page {page=2}')).toBeInTheDocument();
        expect(screen.getByTestId('uct-next-ACE')).toBeDisabled();
        expect(screen.queryByTestId('uct-incomplete-ACE')).not.toBeInTheDocument();
        expect(screen.getByRole('region')).toHaveFocus();
        fireEvent.click(screen.getByTestId('uct-previous-ACE'));
        expect(checkbox('a')).toBeInTheDocument();
        expect(checkProviders).toHaveBeenCalledTimes(2);
    });

    it('never says that the repository is clean before every entry is checked', () => {
        pages = {0: {entries: [], nextOffset: 5000}, 5000: {entries: [], nextOffset: null}};
        renderList();

        expect(screen.queryByTestId('uct-empty-ACE')).not.toBeInTheDocument();
        expect(screen.getByText('orphans.emptyPage')).toBeInTheDocument();
        expect(screen.getByTestId('uct-incomplete-ACE')).toHaveTextContent('{checked=5000}');
        expect(screen.queryByTestId('uct-delete-ACE')).not.toBeInTheDocument();
        fireEvent.click(screen.getByTestId('uct-next-ACE'));

        expect(screen.getByText('orphans.emptyPage')).toBeInTheDocument();
        expect(screen.getByTestId('uct-previous-ACE')).toBeEnabled();
    });

    it('stays on a page that a deletion emptied, from which the user can go back', async () => {
        pages = {0: {entries: [ace('a')], nextOffset: 60}, 60: {entries: [ace('z')], nextOffset: null}};
        refetch.mockImplementation(() => {
            pages = {...pages, 60: {entries: [], nextOffset: null}};
            return Promise.resolve();
        });
        renderList();

        fireEvent.click(screen.getByTestId('uct-next-ACE'));
        fireEvent.click(checkbox('z'));
        await openConfirmation();
        await act(async () => confirm());

        expect(screen.getByRole('status')).toHaveTextContent('result.deleted.one {count=1}');
        fireEvent.click(screen.getByTestId('uct-previous-ACE'));
        expect(checkbox('a')).toBeInTheDocument();
    });

    it('checks the providers before the confirmation and after the deletion', async () => {
        renderList();
        fireEvent.click(checkbox('a'));

        await openConfirmation();
        expect(checkProviders).toHaveBeenCalledOnce();
        await act(async () => confirm());

        expect(checkProviders).toHaveBeenCalledTimes(2);
    });

    it('opens one confirmation for two quick clicks, and none when a provider is unavailable', async () => {
        checkProviders.mockResolvedValue(false);
        renderList();
        fireEvent.click(checkbox('a'));

        fireEvent.click(deleteButton());
        fireEvent.click(deleteButton());
        expect(screen.getByRole('status')).toHaveTextContent('providers.checking');

        await waitFor(() => expect(screen.getByRole('status')).toBeEmptyDOMElement());
        expect(checkProviders).toHaveBeenCalledOnce();
        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    it('reads the state of the providers again when the server refuses the list, and lets the user try again', () => {
        useQuery.mockReturnValue({loading: false, error: graphQLError('PROVIDER_UNAVAILABLE'), refetch});
        renderList();

        expect(checkProviders).toHaveBeenCalledOnce();
        fireEvent.click(screen.getByRole('button', {name: 'providers.checkAgain'}));

        expect(refetch).toHaveBeenCalledOnce();
    });

    it('lists nothing and closes the confirmation when a provider becomes unavailable, but keeps the last result', async () => {
        const {rerender} = renderList();
        fireEvent.click(checkbox('a'));
        await openConfirmation();
        await act(async () => confirm());
        fireEvent.click(checkbox('b'));
        await openConfirmation();

        rerender(<OrphanList isBlocked kind="ACE" checkProviders={checkProviders}/>);

        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
        expect(screen.getByText('orphans.blocked')).toBeInTheDocument();
        expect(screen.getByRole('status')).toHaveTextContent('result.deleted.one {count=1}');
    });

    it('disables every action while a deletion runs', () => {
        useMutation.mockReturnValue([deleteOrphans, {loading: true}]);

        renderList();

        [...screen.getAllByRole('button'), ...screen.getAllByRole('checkbox')].forEach(control => expect(control).toBeDisabled());
    });
});
