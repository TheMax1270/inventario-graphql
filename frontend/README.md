# Frontend — Sistema de Gestión de Inventarios, Equipo 4

Interfaz local en español, independiente del backend. HTML, CSS y JavaScript nativos; servidor/proxy Node con módulos estándar. Sin librerías externas, instalación de paquetes, compilador ni cambios CORS en Spring Boot.

## Ejecutar

Requisito: Node.js 20 o superior. El backend debe estar disponible en `http://localhost:28080/graphql`.

```powershell
cd C:\Users\User\Desktop\Kit_Parcial_ArquiSW\GRAPHQL\frontend
npm.cmd start
```

Abrir **http://localhost:4173**. Mantener esa terminal abierta. `Ctrl+C` detiene solamente el frontend; no toca Docker. También puede ejecutarse `node server.mjs`.

La interfaz y `/graphql` comparten el origen del proxy. El proxy reenvía exclusivamente a `http://localhost:28080/graphql`; no requiere cambiar el backend ni publicar servicios.

Si 4173 está ocupado, elegir un puerto libre sin detener otros procesos:

```powershell
$env:FRONTEND_PORT = '4174'
npm.cmd start
```

Opcional: `GRAPHQL_ENDPOINT` permite configurar la dirección del backend para el proxy. No contiene credenciales. El servidor escucha únicamente en `127.0.0.1`.

## Uso

1. Al abrir se consulta el catálogo real de sedes. Seleccionar una opción identificada por ID y nombre consulta su inventario. También se conserva la consulta directa por ID.
2. Seleccionar tamaño de página y navegar con Anterior/Siguiente. Los totales proceden del backend; la UI presenta páginas desde 1 y envía índices desde 0.
3. En registro, elegir **Seleccionar sede existente** para autocompletar ID, nombre y dirección en campos de solo lectura, o **Registrar sede nueva** para habilitar esos campos. Completar producto y cantidad inicial.
4. Pulsar **Registrar producto** envía una mutation real. Después de éxito se consulta la primera página de esa sede y se muestra la confirmación. La aplicación no reintenta mutations automáticamente.

El precio se envía como cadena decimal exacta, sin conversión a coma flotante. Admite coma o punto como separador, hasta dos decimales y 17 enteros. IDs se conservan como cadenas para evitar pérdida de precisión. Cantidad admite enteros no negativos de 32 bits.

Los errores GraphQL se muestran incluso cuando HTTP responde 200. Un corte de conexión durante un registro puede dejar un resultado desconocido: consultar antes de repetir. Los textos devueltos se insertan mediante `textContent`.

## Validar sin mutations

```powershell
npm.cmd run check
npm.cmd test
```

`check` comprueba sintaxis. `test` verifica validaciones y precisión, sin llamadas HTTP, respuestas exitosas simuladas ni mutations. La validación de lectura del proxy puede hacerse con una query existente:

```powershell
$body = @{ query = '{ __typename }' } | ConvertTo-Json
Invoke-RestMethod http://localhost:4173/graphql -Method Post -ContentType 'application/json' -Body $body
```

Operaciones del esquema real: `inventarioPorSede`, `registrarProductoInventario` y la query adicional `almacenes(page, size)`, definidas en `public/lib.js`. Los contratos previos permanecen intactos. El catálogo carga hasta 100 sedes por solicitud; **Cargar más sedes** permite continuar sin truncar la selección a la primera página. **Actualizar sedes** consulta de nuevo MySQL. Después de un registro exitoso se actualizan listado e inventario y la sede queda disponible para reutilizarla.

## Resultado de validación

Sintaxis correcta y 15 pruebas automatizadas aprobadas, incluyendo autocompletado, modos de registro, catálogo y prevención de regresiones UTF-8. `validation-readonly.json` conserva la validación anterior de solo lectura. En el Prompt 09 se probaron mediante proxy y helpers reales diez comprobaciones, incluyendo mutations en sede nueva y existente; datos identificados `E4_P09`. Resultados locales en `../.validation/prompt09/frontend-live.json`. No se eliminaron registros anteriores. La revisión visual en navegador no pudo completarse porque el acceso de navegador de la sesión no estaba disponible.

Para repetir solo la validación de lectura, con el frontend iniciado: `node scripts/validate-readonly.mjs`. Opcional: `VALIDATION_SITE_ID` selecciona otra sede; usa por defecto la sede previamente registrada `8195786704`. No genera datos ni exige un total fijo.

`node scripts/validate-sites.mjs` repite las pruebas reales de sedes y **crea dos registros de inventario y una sede de prueba**, que conserva. Ejecutarlo solo cuando se quiera repetir esa validación. No forma parte de `npm.cmd test`.

Para ver los selectores actualizados, abrir http://localhost:4173 y recargar con Ctrl+F5. Si el frontend no está iniciado, ejecutar `npm.cmd start`. No es necesario reconstruir una imagen Docker para el frontend.
