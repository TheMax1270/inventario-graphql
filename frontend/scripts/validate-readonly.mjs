import { QUERY } from '../public/lib.js';
import { writeFile } from 'node:fs/promises';
const base = process.env.FRONTEND_URL || 'http://localhost:4173';
const site = process.env.VALIDATION_SITE_ID || '8195786704';
const results = [];
async function query(query, variables) {
  const response = await fetch(base + '/graphql', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ query, variables }) });
  const data = await response.json();
  if (!response.ok || data.errors?.length) throw new Error(JSON.stringify(data.errors || response.status));
  return data.data;
}
for (const asset of ['/', '/styles.css', '/app.js', '/lib.js']) {
  const response = await fetch(base + asset);
  if (!response.ok || !(await response.text()).length) throw new Error('No se pudo servir ' + asset);
  results.push({ check: 'Recurso ' + asset, result: 'OK', status: response.status });
}
for (const [type, operation] of [['Query', 'inventarioPorSede'], ['Mutation', 'registrarProductoInventario']]) {
  const response = await query(`{ __type(name: "${type}") { fields { name } } }`);
  if (!response.__type.fields.some(field => field.name === operation)) throw new Error('Operación no presente en esquema real');
  results.push({ check: 'Introspección de ' + operation + ' (solo lectura)', result: 'OK' });
}
const pages = [];
for (const page of [0, 1]) {
  const response = await query(QUERY, { idSede: site, page, size: 1 });
  const inventory = response.inventarioPorSede;
  if (!Array.isArray(inventory.contenido) || inventory.pagina !== page || inventory.tamanio !== 1) throw new Error('Paginación no compatible');
  pages.push(inventory.contenido.map(item => item.id));
  results.push({ check: `Consulta real página ${page}, tamaño 1`, result: 'OK', rows: inventory.contenido.length, total: inventory.totalElementos });
}
if (pages[0].some(id => pages[1].includes(id))) throw new Error('IDs repetidos en páginas diferentes');
results.push({ check: 'Páginas sin registros repetidos', result: 'OK' });
const invalid = await fetch(base + '/graphql', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ query: QUERY, variables: { idSede: site, page: -1, size: 1 } }) });
const payload = await invalid.json();
if (!payload.errors?.some(error => error.extensions?.classification === 'BAD_REQUEST')) throw new Error('Error GraphQL no recibido');
results.push({ check: 'Error GraphQL real con HTTP 200', result: 'OK', status: invalid.status });
await writeFile(new URL('../validation-readonly.json', import.meta.url), JSON.stringify({ results, mutationsExecuted: 0, browserReview: 'Unavailable: browser access host is unavailable' }, null, 2));
console.log(JSON.stringify(results, null, 2));
