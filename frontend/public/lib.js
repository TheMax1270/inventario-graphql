export const QUERY = `query Inventario($idSede: ID!, $page: Int!, $size: Int!) {
  inventarioPorSede(idSede: $idSede, page: $page, size: $size) {
    contenido { id cantidad producto { id nombre descripcion precioUnitario categoria } almacen { idSede nombre direccion } }
    pagina tamanio totalElementos totalPaginas
  }
}`;
export const MUTATION = `mutation Registrar($input: RegistroInventarioInput!) {
  registrarProductoInventario(input: $input) {
    id cantidad producto { id nombre descripcion precioUnitario categoria } almacen { idSede nombre direccion }
  }
}`;

export function sede(value) {
  const id = String(value ?? '').trim();
  if (!/^\d+$/.test(id) || BigInt(id) < 1n || BigInt(id) > 9223372036854775807n) throw new Error('El ID de sede debe ser un entero positivo válido.');
  return BigInt(id).toString();
}
export function precio(value) {
  const text = String(value ?? '').trim().replace(',', '.');
  if (!/^\d+(?:\.\d{1,2})?$/.test(text)) throw new Error('El precio debe ser no negativo y tener como máximo dos decimales.');
  const [integer, decimal = ''] = text.split('.');
  const normalized = integer.replace(/^0+(?=\d)/, '');
  if (normalized.length > 17) throw new Error('El precio admite como máximo 17 cifras enteras.');
  return normalized + '.' + decimal.padEnd(2, '0');
}
export function cantidad(value) {
  const text = String(value ?? '').trim();
  if (!/^\d+$/.test(text) || Number(text) > 2147483647) throw new Error('La cantidad inicial debe ser un entero entre 0 y 2147483647.');
  return Number(text);
}
export function texto(value, label, max) {
  const clean = String(value ?? '').trim();
  if (!clean || clean.length > max) throw new Error(`${label} es obligatorio y admite hasta ${max} caracteres.`);
  return clean;
}
export function registro(values) {
  return {
    producto: { nombre: texto(values.nombre, 'El nombre del producto', 255), descripcion: texto(values.descripcion, 'La descripción', 2000), precioUnitario: precio(values.precioUnitario), categoria: texto(values.categoria, 'La categoría', 255) },
    almacen: { idSede: sede(values.idSede), nombre: texto(values.nombreAlmacen, 'El nombre de sede', 255), direccion: texto(values.direccion, 'La dirección', 255) },
    cantidadInicial: cantidad(values.cantidadInicial)
  };
}
export function decimalDisplay(value) {
  const [integer, decimal = ''] = String(value).split('.');
  return integer.replace(/\B(?=(\d{3})+(?!\d))/g, '.') + ',' + decimal.padEnd(2, '0');
}
export async function graphql(query, variables, signal) {
  let response;
  try {
    response = await fetch('/graphql', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ query, variables }), signal });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new Error('No se pudo confirmar la respuesta. Si estaba registrando, consulte el inventario antes de repetir el registro.');
  }
  let payload;
  try { payload = await response.json(); } catch { throw new Error('El servicio devolvió una respuesta que no es JSON.'); }
  if (payload.errors?.length) throw new Error(payload.errors.map(error => error.message).join(' '));
  if (!response.ok || !payload.data) throw new Error('No se pudo completar la operación. Compruebe la disponibilidad del servicio.');
  return payload.data;
}


export const SITES_QUERY = `query Almacenes($page: Int!, $size: Int!) {
  almacenes(page: $page, size: $size) {
    contenido { idSede nombre direccion }
    pagina tamanio totalElementos totalPaginas
  }
}`;

export function mergeSites(current, incoming) {
  const sites = new Map(current.map(site => [String(site.idSede), site]));
  for (const site of incoming) sites.set(String(site.idSede), site);
  return [...sites.values()].sort((a, b) => BigInt(a.idSede) < BigInt(b.idSede) ? -1 : BigInt(a.idSede) > BigInt(b.idSede) ? 1 : 0);
}

export function selectedSite(sites, id) {
  const normalized = sede(id);
  const site = sites.find(item => String(item.idSede) === normalized);
  if (!site) throw new Error('Selecciona una sede existente del listado.');
  return { idSede: String(site.idSede), nombre: site.nombre, direccion: site.direccion };
}

export function warehouseValues(values, mode, sites, selectedId) {
  if (mode === 'new') return values;
  const site = selectedSite(sites, selectedId);
  return { ...values, idSede: site.idSede, nombreAlmacen: site.nombre, direccion: site.direccion };
}

export function inventoryPageLabel(page) {
  return page.totalPaginas
    ? `Página ${page.pagina + 1} de ${page.totalPaginas} · ${page.contenido.length} registros visibles`
    : 'Sin páginas disponibles';
}
