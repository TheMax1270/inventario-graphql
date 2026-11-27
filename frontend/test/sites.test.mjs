import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { mergeSites, selectedSite, warehouseValues, inventoryPageLabel } from '../public/lib.js';

const known = [{ idSede: '9223372036854775807', nombre: 'Sede de prueba', direccion: 'Dirección de prueba' }];
test('seleccion conserva ID, nombre y direccion exactos del catalogo', () => {
  assert.deepEqual(selectedSite(known, '9223372036854775807'), known[0]);
  assert.throws(() => selectedSite(known, '1'));
});
test('modo existente autocompleta y no utiliza datos editados manualmente', () => {
  const input = warehouseValues({ nombre: 'Producto', idSede: '5', nombreAlmacen: 'Alterado', direccion: 'Alterada' }, 'existing', known, known[0].idSede);
  assert.equal(input.idSede, known[0].idSede);assert.equal(input.nombreAlmacen, known[0].nombre);assert.equal(input.direccion, known[0].direccion);
});
test('modo nuevo mantiene los campos ingresados', () => {
  const input = { idSede: '8', nombreAlmacen: 'Nueva sede', direccion: 'Nueva dirección' };
  assert.deepEqual(warehouseValues(input, 'new', known, ''), input);
});
test('nuevas paginas y mutation actualizan catalogo sin duplicados ni perdida de precision', () => {
  const sites = mergeSites(known, [{ idSede: '3', nombre: 'Nueva sede', direccion: 'Dirección' }, { ...known[0], direccion: 'Actualizada' }]);
  assert.equal(sites.length, 2);assert.equal(sites[0].idSede, '3');assert.equal(sites[1].direccion, 'Actualizada');
});
test('texto de paginacion y recursos conservan UTF-8 sin mojibake', async () => {
  assert.equal(inventoryPageLabel({ pagina: 0, totalPaginas: 2, contenido: [1,2] }), 'Página 1 de 2 · 2 registros visibles');
  for (const name of ['app.js','index.html','lib.js']) {
    const text = await readFile(new URL('../public/' + name, import.meta.url), 'utf8');
    assert.doesNotMatch(text, /[ÃÂ]|â[€™œ]/, name);
  }
});
