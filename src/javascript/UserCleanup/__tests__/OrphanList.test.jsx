import {vi} from 'vitest';
import {act, fireEvent, render, screen, waitFor, within} from '@testing-library/react';
import {axe} from 'jest-axe';
import {useMutation, useQuery} from '@apollo/client';
import {OrphanList, PAGE_SIZE} from '../OrphanList';

const ace = id => ({id, name: `name-${id}`, path: `/sites/a/j:acl/${id}`, nodeType: 'jnt:ace', reference: `u:${id}`});
const graphQLError = code => Object.assign(new Error('refused'), {graphQLErrors: [{extensions: code ? {code} : undefined}]});

describe('OrphanList', () => {
    let deleteOrphans;
    let refetch;
    let pages;

    beforeEach(() => {
        pages = [{entries: [ace('a'), ace('b'), ace('c')], hasMore: false}];
        refetch = vi.fn(() => Promise.resolve());
        useQuery.mockImplementation((document, {variables}) => ({
            loading: false,
            refetch,
            data: {userCleanup: {orphans: pages[variables.offset / PAGE_SIZE]}}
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

    const checkbox = id => screen.getByRole('checkbox', {name: `orphans.select {path=/sites/a/j:acl/${id}}`});
    const selectAll = () => screen.getByRole('checkbox', {name: 'orphans.selectAll'});
    const deleteButton = () => screen.getByTestId('uct-delete-ACE');
    const confirm = () => fireEvent.click(within(screen.getByRole('dialog')).getByTestId('uct-confirm'));

    it('shows the principal, the path and the type of each permission, without accessibility violation', async () => {
        const {container} = render(<OrphanList kind="ACE"/>);

        expect(screen.getAllByRole('row')).toHaveLength(4);
        expect(screen.getByRole('table', {name: 'orphans.ACE.title'})).toHaveTextContent('u:a/sites/a/j:acl/ajnt:ace');
        expect(deleteButton()).toBeDisabled();
        expect(await axe(container)).toHaveNoViolations();
    });

    it('shows the name of a member, as its reference is an identifier', () => {
        render(<OrphanList kind="MEMBER"/>);

        expect(screen.getByRole('cell', {name: 'name-a'})).toBeInTheDocument();
        expect(screen.queryByText('u:a')).not.toBeInTheDocument();
    });

    it('says that the list is empty', () => {
        pages = [{entries: [], hasMore: false}];

        render(<OrphanList kind="ACE"/>);

        expect(screen.getByTestId('uct-empty-ACE')).toBeInTheDocument();
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
    });

    it('confirms with the number of entries, with Cancel focused, before it deletes', async () => {
        render(<OrphanList kind="ACE"/>);

        fireEvent.click(checkbox('a'));
        fireEvent.click(checkbox('c'));
        expect(selectAll().indeterminate).toBe(true);
        expect(deleteButton()).toHaveTextContent('orphans.delete {count=2}');
        expect(deleteButton()).toHaveAttribute('data-color', 'danger');
        fireEvent.click(deleteButton());

        const dialog = screen.getByRole('dialog');
        expect(dialog).toHaveAccessibleDescription('confirm.ACE {count=2} confirm.providers');
        expect(within(dialog).getByRole('button', {name: 'confirm.cancel'})).toHaveFocus();
        expect(within(dialog).getByTestId('uct-confirm')).toHaveAttribute('data-color', 'danger');
        expect(deleteOrphans).not.toHaveBeenCalled();
        expect(await axe(dialog)).toHaveNoViolations();
    });

    it('deletes nothing when the user cancels, by the button or by Escape, and keeps the selection', () => {
        render(<OrphanList kind="ACE"/>);
        fireEvent.click(checkbox('a'));

        fireEvent.click(deleteButton());
        fireEvent.click(screen.getByRole('button', {name: 'confirm.cancel'}));
        fireEvent.click(deleteButton());
        fireEvent.keyDown(screen.getByRole('dialog'), {key: 'Escape'});

        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
        expect(checkbox('a')).toBeChecked();
        expect(deleteOrphans).not.toHaveBeenCalled();
    });

    it('deletes only the selected entries, announces the number, and reads the list again', async () => {
        render(<OrphanList kind="ACE"/>);

        fireEvent.click(checkbox('a'));
        fireEvent.click(checkbox('b'));
        fireEvent.click(checkbox('a'));
        fireEvent.click(deleteButton());
        confirm();

        await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('result.deleted {count=1}'));
        expect(deleteOrphans).toHaveBeenCalledExactlyOnceWith({variables: {ids: ['b']}});
        expect(refetch).toHaveBeenCalledOnce();
        expect(screen.getByRole('alert')).toBeEmptyDOMElement();
        expect(deleteButton()).toBeDisabled();
        expect(screen.getByRole('region')).toHaveFocus();
    });

    it('selects and clears the whole page', () => {
        render(<OrphanList kind="ACE"/>);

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
        render(<OrphanList kind="ACE"/>);

        fireEvent.click(selectAll());
        fireEvent.click(deleteButton());
        confirm();

        await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('result.refused {count=3}'));
        expect(screen.getAllByRole('listitem').map(item => item.textContent)).toEqual(
            ['/path/b refusal.NOT_ORPHAN', 'c refusal.NOT_FOUND', '/path/d refusal.FAILED']);
        expect(screen.getByRole('status')).toHaveTextContent('result.deleted {count=1}');
    });

    it.each([['INVALID_SELECTION', 'error.INVALID_SELECTION'], [undefined, 'error.DELETE_FAILED']])('shows the failure %s of a deletion, and no success', async (code, key) => {
        deleteOrphans.mockRejectedValue(graphQLError(code));
        render(<OrphanList kind="ACE"/>);

        fireEvent.click(checkbox('a'));
        fireEvent.click(deleteButton());
        confirm();

        await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent(key));
        expect(screen.getByRole('status')).toBeEmptyDOMElement();
    });

    it.each([['PROVIDER_UNAVAILABLE', 'error.PROVIDER_UNAVAILABLE'], [undefined, 'error.LOAD_FAILED']])('shows the reading error %s', (code, key) => {
        useQuery.mockReturnValue({loading: false, error: graphQLError(code), refetch});

        render(<OrphanList kind="ACE"/>);

        expect(screen.getByRole('alert')).toHaveTextContent(key);
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
    });

    it('goes through the pages, and never keeps a selection that is not visible', () => {
        pages = [{entries: [ace('a')], hasMore: true}, {entries: [ace('z')], hasMore: false}];
        render(<OrphanList kind="ACE"/>);
        expect(screen.getByTestId('uct-previous-ACE')).toBeDisabled();
        fireEvent.click(checkbox('a'));

        fireEvent.click(screen.getByTestId('uct-next-ACE'));

        expect(checkbox('z')).not.toBeChecked();
        expect(deleteButton()).toHaveTextContent('{count=0}');
        expect(screen.getByText('orphans.page {page=2}')).toBeInTheDocument();
        expect(screen.getByTestId('uct-next-ACE')).toBeDisabled();
        fireEvent.click(screen.getByTestId('uct-previous-ACE'));
        expect(checkbox('a')).toBeInTheDocument();
    });

    it('returns to the page before when the last page is emptied', async () => {
        pages = [{entries: [ace('a')], hasMore: true}, {entries: [ace('z')], hasMore: false}];
        refetch.mockImplementation(() => {
            pages = [{entries: [ace('a')], hasMore: false}, {entries: [], hasMore: false}];
            return Promise.resolve();
        });
        render(<OrphanList kind="ACE"/>);

        fireEvent.click(screen.getByTestId('uct-next-ACE'));
        fireEvent.click(checkbox('z'));
        fireEvent.click(deleteButton());
        await act(async () => confirm());

        expect(await screen.findByText('orphans.page {page=1}')).toBeInTheDocument();
        expect(checkbox('a')).toBeInTheDocument();
    });

    it('disables every action while a deletion runs', () => {
        useMutation.mockReturnValue([deleteOrphans, {loading: true}]);

        render(<OrphanList kind="ACE"/>);

        [...screen.getAllByRole('button'), ...screen.getAllByRole('checkbox')].forEach(control => expect(control).toBeDisabled());
    });
});
