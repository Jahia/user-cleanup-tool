import de from '../../../main/resources/javascript/locales/de.json';
import en from '../../../main/resources/javascript/locales/en.json';
import fr from '../../../main/resources/javascript/locales/fr.json';

const flatten = (node, prefix = '') => Object.entries(node).flatMap(([key, value]) =>
    typeof value === 'string' ? [[prefix + key, value]] : flatten(value, `${prefix}${key}.`));
const variables = text => (text.match(/{{\w+}}/g) || []).sort();

describe.each([['fr', fr], ['de', de]])('locale %s', (name, locale) => {
    it('has the keys and the variables of the English texts', () => {
        const translated = Object.fromEntries(flatten(locale));
        expect(Object.keys(translated).sort()).toEqual(flatten(en).map(([key]) => key).sort());
        flatten(en).forEach(([key, text]) => expect(variables(translated[key])).toEqual(variables(text)));
    });
});
