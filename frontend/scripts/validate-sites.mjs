// Pruebas reales autorizadas del Prompt 09. Conserva los datos E4_P09 creados.
import { mkdir, writeFile } from 'node:fs/promises';
import { SITES_QUERY, QUERY, MUTATION, mergeSites, selectedSite, warehouseValues, registro } from '../public/lib.js';

const base = process.env.FRONTEND_URL || 'http://localhost:4173';
const checks = [];
async function call(query, variables = {}) {
  const response = await fetch(base + '/graphql', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ query, variables }) });
  const json = await response.json();
  if (!response.ok || json.errors?.length) throw new Error(JSON.stringify(json.errors || response.status));
  return json.data;
}
function check(name, value) {
  if (!value) throw new Error(name);
  checks.push({ name, passed: true }); console.log(name + ': OK');
}
async function catalog() {
  let page = 0, result, sites = [];
  do {
    result = (await call(SITES_QUERY, { page, size: 100 })).almacenes;
    sites = mergeSites(sites, result.contenido); page++;
  } while (page < result.totalPaginas);
  return sites;
}

const before = await catalog();
const stamp = Date.now();
const id = (9000000000000n + BigInt(stamp)).toString();
check('ID nuevo no utilizado', !before.some(site => String(site.idSede) === id));
const values = { nombre: 'E4_P09_NUEVA_' + stamp, descripcion: 'Validación real de selección de sedes', precioUnitario: '9.99', categoria: 'E4_PRUEBA', idSede: id, nombreAlmacen: 'E4_P09_SEDE_' + stamp, direccion: 'Dirección de validación Prompt 09', cantidadInicial: '2' };
const created = (await call(MUTATION, { input: registro(warehouseValues(values, 'new', before, '')) })).registrarProductoInventario;
check('Registro en sede nueva', created.almacen.idSede === id);
const updated = await catalog();
check('Listado actualizado desde MySQL', updated.some(site => String(site.idSede) === id));
check('Sedes anteriores preservadas', before.every(old => updated.some(site => String(site.idSede) === String(old.idSede))));
const selected = selectedSite(updated, id);
check('Autocompletado exacto ID nombre direccion', selected.nombre === values.nombreAlmacen && selected.direccion === values.direccion);
const existingInput = registro(warehouseValues({ ...values, nombre: 'E4_P09_EXISTENTE_' + stamp, idSede: '1', nombreAlmacen: 'No debe enviarse', direccion: 'No debe enviarse' }, 'existing', updated, id));
const reused = (await call(MUTATION, { input: existingInput })).registrarProductoInventario;
check('Registro en sede existente autocompletada', reused.almacen.idSede === id && reused.almacen.nombre === selected.nombre);
const after = await catalog();
check('Reutilizacion sin duplicar almacen', after.length === updated.length && after.filter(site => String(site.idSede) === id).length === 1);
const inventories = [];
for (const page of [0, 1]) inventories.push((await call(QUERY, { idSede: id, page, size: 1 })).inventarioPorSede);
check('Contrato anterior inventario y paginacion', inventories.every(p => p.totalElementos === '2' && p.contenido.length === 1) && inventories[0].contenido[0].id !== inventories[1].contenido[0].id);
const first = (await call(SITES_QUERY, { page: 0, size: 1 })).almacenes;
const second = (await call(SITES_QUERY, { page: 1, size: 1 })).almacenes;
check('Almacenes paginados sin duplicados', first.pagina === 0 && second.pagina === 1 && !first.contenido.some(a => second.contenido.some(b => a.idSede === b.idSede)));
const invalid = await fetch(base + '/graphql', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ query: SITES_QUERY, variables: { page: -1, size: 10 } }) });
check('Paginacion invalida controlada', (await invalid.json()).errors?.some(e => e.extensions?.classification === 'BAD_REQUEST'));
await mkdir(new URL('../../.validation/prompt09/', import.meta.url), { recursive: true });
await writeFile(new URL('../../.validation/prompt09/frontend-live.json', import.meta.url), JSON.stringify({ checks, site: selected, inventoryIds: [created.id, reused.id], notes: 'Mutations reales autorizadas; datos E4_P09 retenidos. Helpers del frontend y proxy real; sin automatización visual de navegador.' }, null, 2));
