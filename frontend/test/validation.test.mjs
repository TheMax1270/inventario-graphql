import test from 'node:test';
import assert from 'node:assert/strict';
import { sede, precio, cantidad, texto, decimalDisplay } from '../public/lib.js';

test('ID conserva precision de 64 bits sin usar Number', () => {
  assert.equal(sede('9223372036854775807'), '9223372036854775807');
  assert.equal(sede('000123'), '123');
});
test('ID rechaza valores nulos, negativos, decimales y fuera de rango', () => {
  for (const value of ['', '0', '-1', '1.5', 'abc', '9223372036854775808']) assert.throws(() => sede(value));
});
test('precio conserva el decimal exacto y normaliza coma', () => {
  assert.equal(precio('99999999999999999.99'), '99999999999999999.99');
  assert.equal(precio('12,5'), '12.50');
  assert.equal(precio('0000.00'), '0.00');
});
test('precio admite cero sin redondear', () => {
  assert.equal(precio('0'), '0.00');
  assert.throws(() => precio('0.001'));
});
test('precio rechaza negativos, exponentes y exceso de precision', () => {
  for (const value of ['-0.01', '1e2', '100000000000000000.00', '', 'NaN', '1,2,3']) assert.throws(() => precio(value));
});
test('cantidad acepta cero y limite entero GraphQL', () => {
  assert.equal(cantidad('0'), 0);
  assert.equal(cantidad('2147483647'), 2147483647);
});
test('cantidad rechaza negativos, decimales y desbordamiento', () => {
  for (const value of ['-1', '1.2', '2147483648', '', '1e3']) assert.throws(() => cantidad(value));
});
test('campos obligatorios rechazan espacios y exceso de longitud', () => {
  assert.throws(() => texto('  ', 'Campo', 10));
  assert.throws(() => texto('12345678901', 'Campo', 10));
  assert.equal(texto('  valor  ', 'Campo', 10), 'valor');
});
test('presentacion del precio no pierde centavos ni inventa moneda', () => {
  assert.equal(decimalDisplay('99999999999999999.99'), '99.999.999.999.999.999,99');
  assert.equal(decimalDisplay('12.50'), '12,50');
});

test('interfaz conserva acentos en UTF-8 y etiquetas de formulario', async () => {
  const { readFile } = await import('node:fs/promises');
  const html = await readFile(new URL('../public/index.html', import.meta.url), 'utf8');
  assert.ok(html.includes('Sistema de Gesti\u00f3n de Inventarios'));
  assert.doesNotMatch(html, /[a-zA-Z]\?[a-zA-Z]/);
  for (const id of ['search-id','product-name','price','warehouse-id','quantity']) assert.ok(html.includes(`for="${id}"`));
});
