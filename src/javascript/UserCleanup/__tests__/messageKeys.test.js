import fs from 'fs';
import path from 'path';
import i18next from 'i18next';
import {countKey} from '../messageKeys';

const LOCALES = path.resolve(__dirname, '../../../main/resources/javascript/locales');
const read = locale => JSON.parse(fs.readFileSync(path.join(LOCALES, `${locale}.json`), 'utf8'));
const KEYS = ['confirm.ACE', 'confirm.MEMBER', 'confirm.delete', 'result.deleted', 'result.refused'];

// The i18next instance belongs to Jahia, and the plural keys that it looks for depend on its JSON format
describe.each(['v3', 'v4'])('messages with a count, with the JSON format %s of i18next', compatibilityJSON => {
    it.each(['de', 'en', 'fr'])('has a text for one entry and for several entries in %s', async locale => {
        const instance = i18next.createInstance();
        await instance.init({lng: locale, compatibilityJSON, resources: {[locale]: {translation: read(locale)}}});

        KEYS.forEach(key => {
            const [one, several] = [1, 2].map(count => instance.t(countKey(key, count), {count}));
            expect(one).toMatch(/^(.* )?1 /);
            expect(several).toMatch(/^(.* )?2 /);
            expect(several.replace('2', '1')).not.toBe(one);
        });
    });
});
