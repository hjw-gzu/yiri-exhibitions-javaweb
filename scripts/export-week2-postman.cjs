// Re-export the runnable collection through Postman's official Collection SDK.
const fs = require('node:fs');
const path = require('node:path');
const toolsDirectory = process.env.NEWMAN_MODULE_DIR;
if (!toolsDirectory) throw new Error('Set NEWMAN_MODULE_DIR to your local Newman installation prefix.');
const sdk = require(require.resolve('postman-collection', { paths: [toolsDirectory] }));
const file = path.join(__dirname, '../docs/api-test/week2.postman_collection.json');
const source = JSON.parse(fs.readFileSync(file, 'utf8'));
const exported = new sdk.Collection(source).toJSON();
if (exported.item.length !== source.item.length) throw new Error('Unexpected item count after export');
fs.writeFileSync(file, JSON.stringify(exported, null, 2) + '\n');
console.log('Postman Collection SDK exported ' + exported.item.length + ' requests.');
