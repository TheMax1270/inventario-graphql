import { QUERY, MUTATION, sede, registro, decimalDisplay, graphql } from './lib.js';

const $ = id => document.getElementById(id);
const state = { site: null, page: 0, size: 10, totalPages: 0, loading: false, controller: null, sequence: 0, registering: false };

function notice(id, message, type = '') {
  const element = $(id);
  element.textContent = message;
  element.className = 'notice' + (type ? ' ' + type : '');
  element.setAttribute('role', type === 'error' ? 'alert' : 'status');
  element.hidden = !message;
}
function controls() {
  $('search-button').disabled = state.loading;
  $('search-button').textContent = state.loading ? 'Consultandoâ€¦' : 'Consultar inventario';
  $('page-size').disabled = state.loading;
  $('previous').disabled = state.loading || state.page <= 0 || !state.site;
  $('next').disabled = state.loading || !state.site || state.page + 1 >= state.totalPages;
  $('table-region').setAttribute('aria-busy', String(state.loading));
}
function clearInventory() {
  $('inventory-body').replaceChildren();
  $('warehouse').hidden = true;
  $('total-records').textContent = 'â€”';
  $('total-pages').textContent = 'â€”';
  $('current-site').textContent = 'â€”';
  $('page-label').textContent = 'Sin consulta disponible';
  $('empty-state').hidden = false;
  $('empty-state').querySelector('h3').textContent = state.loading ? 'Consultando inventarioâ€¦' : 'No se pudo cargar el inventario';
  $('empty-state').querySelector('p').textContent = state.loading ? 'Estamos consultando los datos de la sede seleccionada.' : 'Revisa el mensaje anterior y vuelve a consultar.';
}
function cell(row, text, className = '') {
  const td = document.createElement('td'); td.className = className; td.textContent = text; row.append(td); return td;
}
function render(page, id) {
  state.site = id; state.page = page.pagina; state.totalPages = page.totalPaginas;
  $('total-records').textContent = page.totalElementos;
  $('total-pages').textContent = String(page.totalPaginas);
  $('current-site').textContent = id;
  $('page-label').textContent = page.totalPaginas ? `PÃ¡gina ${page.pagina + 1} de ${page.totalPaginas} Â· ${page.contenido.length} registros visibles` : 'Sin pÃ¡ginas disponibles';
  $('inventory-body').replaceChildren();
  for (const item of page.contenido) {
    const row = document.createElement('tr');
    const productCell = cell(row, '', 'product-cell');
    const name = document.createElement('strong'); name.textContent = item.producto.nombre;
    const description = document.createElement('span'); description.className = 'description'; description.textContent = item.producto.descripcion;
    const idLabel = document.createElement('span'); idLabel.className = 'product-id'; idLabel.textContent = `Producto #${item.producto.id}`;
    productCell.append(name, description, idLabel);
    cell(row, item.producto.categoria);
    cell(row, decimalDisplay(item.producto.precioUnitario), 'numeric');
    const stock = cell(row, '', 'numeric');
    const badge = document.createElement('span'); badge.className = 'stock'; badge.textContent = String(item.cantidad); stock.append(badge);
    $('inventory-body').append(row);
  }
  $('empty-state').hidden = page.contenido.length > 0;
  $('empty-state').querySelector('h3').textContent = 'No hay productos en esta pÃ¡gina';
  $('empty-state').querySelector('p').textContent = 'Esta consulta no contiene registros. Puedes registrar un producto o consultar otra sede.';
  const warehouse = page.contenido[0]?.almacen;
  $('warehouse').replaceChildren(); $('warehouse').hidden = !warehouse;
  if (warehouse) {
    const title = document.createElement('strong'); title.textContent = warehouse.nombre;
    const address = document.createElement('span'); address.textContent = warehouse.direccion;
    $('warehouse').append(title, address);
  }
}
async function load(id, page = 0) {
  state.controller?.abort();
  state.controller = new AbortController();
  const sequence = ++state.sequence;
  state.loading = true;
  state.totalPages = 0;
  notice('search-feedback', ''); clearInventory(); controls();
  try {
    const data = await graphql(QUERY, { idSede: id, page, size: state.size }, state.controller.signal);
    if (sequence !== state.sequence) return false;
    render(data.inventarioPorSede, id);
    return true;
  } catch (error) {
    if (error.name === 'AbortError' || sequence !== state.sequence) return false;
    state.site = null; state.page = 0; state.totalPages = 0;
    notice('search-feedback', error.message, 'error');
    state.loading = false; clearInventory();
    return false;
  } finally {
    if (sequence === state.sequence) { state.loading = false; controls(); }
  }
}
$('search-form').addEventListener('submit', event => {
  event.preventDefault();
  try { const id = sede($('search-id').value); state.size = Number($('page-size').value); load(id); }
  catch (error) { notice('search-feedback', error.message, 'error'); $('search-id').focus(); }
});
$('page-size').addEventListener('change', () => {
  state.size = Number($('page-size').value);
  if (state.site) load(state.site);
});
$('previous').addEventListener('click', () => { if (!state.loading && state.page > 0) load(state.site, state.page - 1); });
$('next').addEventListener('click', () => { if (!state.loading && state.page + 1 < state.totalPages) load(state.site, state.page + 1); });
$('register-form').addEventListener('submit', async event => {
  event.preventDefault();
  if (state.registering) return;
  let input;
  try { input = registro(Object.fromEntries(new FormData(event.currentTarget))); }
  catch (error) { notice('register-feedback', error.message, 'error'); return; }
  state.registering = true;
  document.querySelectorAll('#register-form fieldset').forEach(fieldset => { fieldset.disabled = true; });
  $('register-button').disabled = true; $('register-button').textContent = 'Registrandoâ€¦';
  notice('register-feedback', '');
  try {
    const data = await graphql(MUTATION, { input });
    const saved = data.registrarProductoInventario;
    if (!saved?.id) throw new Error('No se pudo confirmar el registro. Consulta el inventario antes de repetirlo.');
    notice('register-feedback', `Producto registrado correctamente. Registro de inventario #${saved.id}.`, 'success');
    $('search-id').value = saved.almacen.idSede;
    state.size = Number($('page-size').value);
    // Retener datos de sede, pero limpiar los campos del producto ya registrado.
    for (const id of ['product-name', 'description', 'price', 'category', 'quantity']) $(id).value = '';
    const refreshed = await load(saved.almacen.idSede);
    if (!refreshed) notice('register-feedback', `El registro #${saved.id} fue exitoso, pero no se pudo actualizar la tabla. Consulta nuevamente; no repitas el registro.`, 'success');
  } catch (error) { notice('register-feedback', error.message, 'error'); }
  finally { document.querySelectorAll('#register-form fieldset').forEach(fieldset => { fieldset.disabled = false; }); state.registering = false; $('register-button').disabled = false; $('register-button').textContent = 'Registrar producto'; }
});
