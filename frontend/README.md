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

1. Consultar inventario con un ID de sede válido. No se cargan datos ficticios ni se ejecutan consultas automáticas al abrir.
2. Seleccionar tamaño de página y navegar con Anterior/Siguiente. Los totales proceden del backend; la UI presenta páginas desde 1 y envía índices desde 0.
3. Completar producto, sede y cantidad inicial. Una sede existente requiere nombre y dirección coherentes con los registrados.
4. Pulsar **Registrar producto** envía una mutation real. Después de éxito se consulta la primera página de esa sede y se muestra la confirmación. La aplicación no reintenta mutations automáticamente.

El precio se envía como cadena decimal exacta, sin conversión a coma flotante. Admite coma o punto como separador, hasta dos decimales y 17 enteros. IDs se conservan como cadenas para evitar pérdida de precisión. Cantidad admite enteros no negativos de 32 bits.

Los errores GraphQL se muestran incluso cuando HTTP responde 200. Un corte de conexión durante un registro puede dejar un resultado desconocido: consultar antes de repetir. Los textos devueltos se insertan mediante `textContent`.

## Validar sin mutations

```powershell
npm run check
npm test
```

`check` comprueba sintaxis. `test` verifica validaciones y precisión, sin llamadas HTTP, respuestas exitosas simuladas ni mutations. La validación de lectura del proxy puede hacerse con una query existente:

```powershell
$body = @{ query = '{ __typename }' } | ConvertTo-Json
Invoke-RestMethod http://localhost:4173/graphql -Method Post -ContentType 'application/json' -Body $body
```

Operaciones reutilizadas del esquema real: `inventarioPorSede` y `registrarProductoInventario`, definidas en `public/lib.js`. La mutation se implementó pero no se ejecutó durante el desarrollo. Su recorrido de escritura queda para la prueba manual autorizada del usuario.

## Resultado de validación

Sintaxis correcta y 10 pruebas automatizadas aprobadas. Se comprobaron recursos HTTP, introspección de las operaciones existentes, dos páginas reales sin IDs repetidos y un error GraphQL real a través del proxy. Resumen en `validation-readonly.json`. No se ejecutaron mutations. La revisión visual en navegador no pudo completarse porque el acceso de navegador de la sesión no estaba disponible.

Para repetir solo la validación de lectura, con el frontend iniciado: `node scripts/validate-readonly.mjs`. Opcional: `VALIDATION_SITE_ID` selecciona otra sede; usa por defecto la sede previamente registrada `8195786704`. No genera datos ni exige un total fijo.
