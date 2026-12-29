import {vi} from 'vitest';
import {act, fireEvent, render, screen, within} from '@testing-library/react';
import {axe} from 'jest-axe';
import {useMutation, useQuery} from '@apollo/client';
import {UserCleanupAdmin} from '../UserCleanup';
import {GET_PROVIDERS} from '../UserCleanup.gql';

const ldap = state => ({type: 'USER', key: 'ldap.users', mountPoint: '/users/providers/ldap', state, isAvailable: state === 'AVAILABLE'});
const orphan = {id: 'a', name: 'a', path: '/a', nodeType: 'jnt:ace', reference: 'u:a'};

describe('UserCleanupAdmin', () => {
    let refetch;

    const answerProviders = answer => useQuery.mockImplementation((document, {skip}) => document === GET_PROVIDERS ?
        {loading: false, refetch, ...answer} :
        {loading: false, refetch: vi.fn(() => Promise.resolve()), data: skip ? undefined : {userCleanup: {orphans: {entries: [orphan], nextOffset: null}}}});
    const withProviders = (...providers) => answerProviders({data: {userCleanup: {providers}}});
    const lists = () => ['ACE', 'MEMBER'].map(kind => screen.getByTestId(`uct-list-${kind}`));

    beforeEach(() => {
        refetch = vi.fn();
        useMutation.mockReturnValue([vi.fn(), {loading: false}]);
    });

    it('shows the providers and both lists, without accessibility violation', async () => {
        withProviders(ldap('AVAILABLE'));

        const {container} = render(<UserCleanupAdmin/>);

        expect(screen.getByRole('heading', {level: 1, name: 'title'})).toBeInTheDocument();
        expect(screen.getByRole('table', {name: 'providers.title'})).toHaveTextContent('/users/providers/ldap');
        expect(screen.getByText('providers.states.AVAILABLE')).toBeInTheDocument();
        expect(screen.getByRole('note')).toHaveTextContent('warning');
        expect(screen.getByTestId('uct-list-ACE')).toBeInTheDocument();
        expect(screen.getByTestId('uct-list-MEMBER')).toBeInTheDocument();
        expect(await axe(container)).toHaveNoViolations();
    });

    // On a narrow screen a table scrolls, so the keyboard must reach it
    it('lets the keyboard scroll each table', () => {
        withProviders(ldap('AVAILABLE'));

        render(<UserCleanupAdmin/>);

        screen.getAllByRole('table').forEach(table => expect(table.parentElement).toHaveAttribute('tabindex', '0'));
        expect(screen.getAllByRole('table')).toHaveLength(3);
    });

    it('says that there is no external provider, and still lists', () => {
        withProviders();

        render(<UserCleanupAdmin/>);

        expect(screen.getByTestId('uct-no-provider')).toBeInTheDocument();
        expect(screen.getByTestId('uct-list-ACE')).toBeInTheDocument();
    });

    it.each(['NOT_MOUNTED', 'NOT_AVAILABLE', 'NO_ENTRY'])('lists nothing while a provider is %s, and lets the user check again', async state => {
        withProviders(ldap('AVAILABLE'), {...ldap(state), type: 'GROUP'});

        const {container} = render(<UserCleanupAdmin/>);

        expect(screen.getAllByRole('alert')[0]).toHaveTextContent('blocked');
        expect(screen.getByText(`providers.states.${state}`)).toBeInTheDocument();
        expect(screen.queryByTestId('uct-no-provider')).not.toBeInTheDocument();
        lists().forEach(list => expect(list).toHaveTextContent('orphans.blocked'));
        expect(screen.queryByRole('checkbox')).not.toBeInTheDocument();
        expect(await axe(container)).toHaveNoViolations();
        fireEvent.click(screen.getByRole('button', {name: 'providers.checkAgain'}));
        expect(refetch).toHaveBeenCalledOnce();
    });

    it.each(['CONFIGURATION_WITHOUT_PROVIDER', 'MODULE_STOPPED'])('names what has no running provider, and what to do, when it is %s', async state => {
        withProviders({type: 'USER_OR_GROUP', key: 'the-name', mountPoint: null, state, isAvailable: false});

        const {container} = render(<UserCleanupAdmin/>);

        expect(screen.getByTestId('uct-blocked')).toBeInTheDocument();
        const row = screen.getByRole('cell', {name: 'the-name'}).closest('tr');
        expect(row).toHaveTextContent('providers.types.USER_OR_GROUP');
        expect(row).toHaveTextContent('providers.noMountPoint');
        expect(row).toHaveTextContent(`providers.states.${state}`);
        lists().forEach(list => expect(list).toHaveTextContent('orphans.blocked'));
        expect(await axe(container)).toHaveNoViolations();
    });

    it('opens the confirmation only after the providers are checked again', async () => {
        withProviders(ldap('AVAILABLE'));
        refetch.mockResolvedValue({data: {userCleanup: {providers: [ldap('AVAILABLE')]}}});
        render(<UserCleanupAdmin/>);
        fireEvent.click(within(lists()[0]).getByRole('checkbox', {name: /select /}));

        fireEvent.click(screen.getByTestId('uct-delete-ACE'));

        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
        expect(await screen.findByRole('dialog')).toBeInTheDocument();
        expect(refetch).toHaveBeenCalledOnce();
    });

    it.each([
        ['is no longer available', () => Promise.resolve({data: {userCleanup: {providers: [ldap('NOT_MOUNTED')]}}})],
        ['cannot be read', () => Promise.reject(new Error('refused'))]
    ])('opens no confirmation when a provider %s', async (_, answer) => {
        vi.spyOn(console, 'error').mockImplementation(() => {});
        withProviders(ldap('AVAILABLE'));
        refetch.mockImplementation(answer);
        render(<UserCleanupAdmin/>);
        fireEvent.click(within(lists()[0]).getByRole('checkbox', {name: /select /}));

        await act(async () => fireEvent.click(screen.getByTestId('uct-delete-ACE')));

        expect(refetch).toHaveBeenCalledOnce();
        expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    it('lists nothing and shows no old state when they cannot be read again', () => {
        answerProviders({error: new Error('refused'), previousData: {userCleanup: {providers: [ldap('AVAILABLE')]}}});

        render(<UserCleanupAdmin/>);

        expect(screen.getAllByRole('alert')[0]).toHaveTextContent('error.LOAD_FAILED');
        expect(screen.queryByRole('table')).not.toBeInTheDocument();
        lists().forEach(list => expect(list).toHaveTextContent('orphans.blocked'));
    });

    it('lists nothing when the providers cannot be read', () => {
        answerProviders({error: Object.assign(new Error('refused'), {graphQLErrors: [{extensions: {code: 'READ_FAILED'}}]})});

        render(<UserCleanupAdmin/>);

        expect(screen.getByRole('alert')).toHaveTextContent('error.READ_FAILED');
        expect(screen.queryByTestId('uct-list-ACE')).not.toBeInTheDocument();
    });

    it('shows a loader while it reads the providers', () => {
        answerProviders({loading: true});

        render(<UserCleanupAdmin/>);

        expect(screen.getByTestId('loader')).toBeInTheDocument();
        expect(screen.queryByTestId('uct-list-ACE')).not.toBeInTheDocument();
    });

    it('names the page in the browser tab, and restores the title', () => {
        document.title = 'before';
        withProviders();

        const {unmount} = render(<UserCleanupAdmin/>);
        expect(document.title).toContain('title');
        unmount();

        expect(document.title).toBe('before');
    });
});
