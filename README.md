# Inventarios de almac?n ? Equipo 4

Backend Java 21 / Spring Boot 3.5.16 para registrar productos y consultar inventario por sede mediante GraphQL. Reutiliza la plantilla existente; no incluye frontend ni HATEOAS.

## Clonar y preparar una nueva instalacion

```powershell
git clone https://github.com/TheMax1270/inventario-graphql.git
cd inventario-graphql
Copy-Item .env.example .env
```

En una instalacion nueva, completar en `.env` las contrasenas de MySQL y Grafana antes de ejecutar `docker compose up --build -d`. `.env` no se publica. No sobrescribir el `.env` de una instalacion existente ni borrar sus volumenes.

El frontend esta terminado y es independiente del backend. En otra terminal:

```powershell
cd frontend
npm.cmd start
```

Abrir http://localhost:4173. `npm.cmd` evita el bloqueo de `npm.ps1` en PowerShell; tambien se puede ejecutar `node server.mjs`. No requiere instalar paquetes. Instrucciones completas en [frontend/README.md](frontend/README.md).


## Arquitectura y modelo

`controller` delega en `service`; `repository` usa JPA/Hibernate; `entity` representa tablas; `dto` contiene entradas y respuestas; `config` configura escalares y cach?; `exception` controla errores GraphQL. Inyecci?n por constructor. Las entidades no se exponen: las relaciones LAZY se convierten a DTO dentro de la transacci?n y la consulta usa EntityGraph para evitar N+1. Sin relaciones bidireccionales ni referencias circulares.

- **Producto**: ID autogenerado, nombre, descripci?n, precioUnitario `DECIMAL(19,2)`, categor?a.
- **Almac?n**: idSede suministrado, nombre y direcci?n.
- **Inventario**: ID autogenerado, FK producto, FK almac?n, cantidad; unicidad `(producto_id, almacen_id_sede)`.

Cada mutation crea un producto nuevo y su inventario. No existe un identificador de producto en la entrada para reutilizar productos. Una sede existente se reutiliza solo si nombre y direcci?n coinciden despu?s de recortar espacios; una discrepancia produce BAD_REQUEST. La sede debe ser positiva, los textos obligatorios y no vac?os, precio y cantidad no negativos. El precio admite hasta 17 enteros y dos decimales sin redondeo silencioso. Los errores se devuelven en `errors` de GraphQL, con HTTP 200 cuando la operaci?n llega al motor.

Diagramas Mermaid: [modelo relacional](docs/modelo-relacional.mmd) y [componentes](docs/componentes.mmd). Representan ?nicamente el c?digo y servicios configurados.

## Tecnolog?as

Java 21, Maven 3.6.3+, Spring Boot 3.5.16; Web, GraphQL, Data JPA, MySQL Connector, Lombok, Actuator, Micrometer Prometheus y pruebas Spring Boot/GraphQL. Se agregan solamente Spring Cache y Spring Data Redis, con versiones administradas por Boot. Servicios: MySQL 8.4, Redis 7.4, Prometheus 3.2.1 y Grafana 11.6.0. Dockerfile conserva Maven 3.9.14 / Temurin 21 y JRE 21.

## Entorno y credenciales

`.env` local persistente est? excluido de Git y Docker. No imprimirlo ni pegarlo en evidencias. El `.env` persistente fue reconciliado con la configuraci?n del contenedor MySQL anterior y se comprob? el acceso efectivo con el usuario de aplicaci?n. Se reutiliza intacto `kit-graphql-template_mysql-data`; tambi?n se recuper? localmente la configuraci?n de Grafana. No hacen falta variables temporales para iniciar con Compose. Editar `.env` no cambia usuarios existentes; no borrar vol?menes para resolver incompatibilidades.

| Variables | Valor por defecto / uso |
|---|---|
| DB_HOST, DB_PORT | localhost, 3306 para ejecuci?n local; mysql, 3306 en Compose |
| DB_NAME, DB_USERNAME, DB_PASSWORD | Base, usuario y contrase?a; definidos en `.env` local |
| MYSQL_ROOT_PASSWORD | Solo inicializaci?n del servicio MySQL |
| SERVER_PORT / APP_HOST_PORT | 8080 dentro de Compose / 28080 publicado |
| JPA_DDL_AUTO, JPA_SHOW_SQL | update, false |
| REDIS_HOST, REDIS_PORT, REDIS_DATABASE | localhost, 6379, 0; Compose usa redis:6379 |
| REDIS_PASSWORD | Vac?o por defecto; Redis sin puerto publicado en red interna |
| CACHE_TYPE | redis; simple solo para pruebas independientes |
| GRAPHQL_HTTP_PATH | /graphql |
| GRAPHIQL_ENABLED, GRAPHIQL_PATH | true para desarrollo, /graphiql |
| ACTUATOR_BASE_PATH, ACTUATOR_EXPOSURE | /actuator; health,info,prometheus |
| PROMETHEUS_ENABLED | true |
| COMPOSE_PROJECT_NAME | kit-graphql-template |
| PROMETHEUS_HOST_PORT, GRAFANA_HOST_PORT | 29090, 23000 |
| GRAFANA_ADMIN_USER, GRAFANA_ADMIN_PASSWORD | Usuario y contrase?a de administraci?n |

Spring Boot no carga `.env` autom?ticamente; Compose s? lo usa para interpolaci?n. Para Maven local se pueden exportar sus variables sin mostrarlas:

```powershell
Get-Content .env | ForEach-Object {
  if ($_ -match '^([A-Z_]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
  }
}
mvn spring-boot:run
```

MySQL y Redis deben estar disponibles en las direcciones exportadas. Compose no publica sus puertos; para ejecutar el backend fuera de Docker se requieren instancias accesibles aparte. No agregar publicaciones sobre servicios preexistentes sin revisarlas.

## Operaciones GraphQL

### Selección de almacenes

Se añade `almacenes(page: Int = 0, size: Int = 10): AlmacenPagina!`, con ID, nombre, dirección y metadatos de paginación. Usa el repositorio de almacenes existente, DTO y orden ascendente por `idSede`; admite tamaños de 1 a 100. No modifica `inventarioPorSede` ni `registrarProductoInventario`.

```graphql
query Sedes($page: Int = 0, $size: Int = 10) {
  almacenes(page: $page, size: $size) {
    contenido { idSede nombre direccion }
    pagina tamanio totalElementos totalPaginas
  }
}
```

En http://localhost:4173 se puede seleccionar una sede por ID y nombre. El registro distingue sede existente (datos autocompletados y de solo lectura) de sede nueva (datos editables). El catálogo se pagina con **Cargar más sedes** y se refresca después de registrar. Se conserva la consulta manual por ID y se corrigió la codificación UTF-8 de la paginación. Detalles en `frontend/README.md`.

GraphiQL: http://localhost:28080/graphiql. HTTP POST JSON: http://localhost:28080/graphql. GraphiQL permanece habilitado para el parcial; deshabilitarlo fuera del entorno de desarrollo.

Mutation completa:

```graphql
mutation Registrar($input: RegistroInventarioInput!) {
  registrarProductoInventario(input: $input) {
    id cantidad
    producto { id nombre descripcion precioUnitario categoria }
    almacen { idSede nombre direccion }
  }
}
```

Variables:

```json
{
  "input": {
    "producto": {"nombre":"Cuaderno","descripcion":"Cuaderno de 100 hojas","precioUnitario":"12.50","categoria":"Papeleria"},
    "almacen": {"idSede":"1","nombre":"Sede Centro","direccion":"Calle 10 # 20-30"},
    "cantidadInicial":25
  }
}
```

Query paginada:

```graphql
query Inventario($idSede: ID!, $page: Int = 0, $size: Int = 10) {
  inventarioPorSede(idSede: $idSede, page: $page, size: $size) {
    contenido {
      id cantidad
      producto { id nombre descripcion precioUnitario categoria }
      almacen { idSede nombre direccion }
    }
    pagina tamanio totalElementos totalPaginas
  }
}
```

Variables: `{"idSede":"1","page":0,"size":10}`. P?ginas desde cero, tama?o 1?100, orden ascendente estable por ID de inventario. Una sede sin registros devuelve una p?gina vac?a. Los escalares propios evitan librer?as adicionales: `BigDecimal` se transporta como cadena JSON exacta (`"12.50"`); `Long` retorna `totalElementos` como cadena para no truncar un contador de 64 bits. IDs se manejan como ID GraphQL. Archivos listos para copiar en `docs/operaciones.graphql` y `docs/*.variables.json`.

## Cach? Redis

MySQL es la fuente principal. `InventarioConsultaService` cachea DTO Serializable, nunca entidades. Clave `inventario::<idSede>:<page>:<size>`, TTL fijo de cinco minutos, estad?sticas habilitadas. El servicio valida antes de entrar al m?todo cacheable, incluso en hits. El listener `AFTER_COMMIT` invalida globalmente `inventario` despu?s de confirmar un registro; rollback no invalida. Se usa serializaci?n JDK para los DTO propios: mantener Redis en una red confiable y sin acceso p?blico.

Redis es requerido en ejecuci?n normal. Un fallo de Redis durante la consulta se devuelve controladamente. Si falla el listener de invalidaci?n despu?s del commit, Spring registra el fallo y la operaci?n en MySQL ya qued? confirmada; no hay reversi?n ni reintento autom?tico. El TTL limita la vida de entradas antiguas. Revisar salud/logs de Redis antes de continuar si ocurre ese fallo. La comprobaci?n real de TTL, serializaci?n e invalidaci?n contra Redis queda en el perfil de integraci?n.

## Docker: despliegue persistente

La configuraci?n y la imagen actualizadas fueron validadas y los cinco servicios est?n desplegados. Para volver a iniciar el mismo proyecto, desde esta carpeta:

```powershell
docker compose config --quiet
docker compose up --build -d
```

Se conserva proyecto y vol?menes existentes; no ejecutar `down -v` sobre datos del parcial. App espera healthchecks de MySQL y Redis. Se mantienen puertos 28080, 29090 y 23000, publicados solo en 127.0.0.1; MySQL/Redis solo internos. Redis es cach? ef?mera sin volumen de datos. No cambiar versiones ni retirar recursos ajenos.

## Observabilidad

- Salud: http://localhost:28080/actuator/health (incluye MySQL/Redis en salud agregada; detalles ocultos).
- M?tricas: http://localhost:28080/actuator/prometheus.
- Prometheus: http://localhost:29090; target `app:8080` configurado en `prometheus.yml`.
- Grafana: http://localhost:23000; login con `.env`.

Grafana aprovisiona autom?ticamente la fuente `Prometheus` (`http://prometheus:9090`, UID `prometheus`) y el dashboard **Inventario - Equipo 4** desde `grafana/`. Paneles: UP, solicitudes HTTP/s, latencia media HTTP, heap JVM, Hikari activas/pendientes, hits/misses y puts de cach?. Son m?tricas de Micrometer disponibles por los componentes instalados; no son m?tricas de negocio inventadas. Algunas series aparecen solo despu?s de tr?fico y uso de cach?, y tasas requieren m?s de una recolecci?n. Las estad?sticas Redis son locales a la instancia del backend. La API de Grafana confirm? el dashboard y la fuente aprovisionados; las ocho consultas de panel devolvieron muestras reales y finitas desde Prometheus. Las capturas visuales definitivas se realizan manualmente. Si cambia la ruta Actuator, actualizar `metrics_path`.

## Pruebas

```powershell
mvn clean verify
```

Ejecuta pruebas independientes de Docker/MySQL/Redis: servicio con repositorios simulados, validaciones, paginaci?n y separaci?n de sedes, operaciones GraphQL, cach? con proveedor en memoria y eventos transaccionales, serializaci?n de DTO y las pruebas de infraestructura anteriores. Las pruebas de cach? usan un transaction manager de prueba sin BD: verifican fases commit/rollback, no persistencia f?sica.

Tres pruebas externas (`InventarioExternalIT`) se ejecutan separadamente mediante el perfil integration, usando una base MySQL exclusiva de pruebas y una base l?gica Redis vac?a:

```powershell
# Exportar DB_* y REDIS_* de las instancias de prueba antes del comando.
mvn -Pintegration clean verify
```

Validan registros/paginaci?n entre sedes, claves y TTL Redis, invalidaci?n despu?s del commit, restricciones FK/UNIQUE en MySQL y query GraphQL sobre inventario persistido. Limpian ?nicamente registros creados por ellas; la cach? de inventario se invalida globalmente, por lo que no usar el perfil contra datos de otro entorno. No requieren Testcontainers ni dependencias nuevas de testing.

Resultado exacto de la ejecuci?n normal: consultar `build-validation.log` y `target/surefire-reports`. La validaci?n real del dominio est? organizada en `../EVIDENCIAS/equipo4-despliegue/`, con respuestas GraphQL, claves/TTL/hits Redis, esquema y registros MySQL, consultas Prometheus y configuraci?n Grafana. El resultado definitivo del perfil integration se guarda en `compilacion-pruebas/test-summary.json`.

Validaci?n integral final: **BUILD SUCCESS**, 33 pruebas aprobadas (30 independientes + 3 externas), 0 fallidas, 0 errores y 0 omitidas. `docker compose config --quiet`, construcci?n de imagen y despliegue completados. Resumen verificable en `docs/validacion.json` y `../EVIDENCIAS/equipo4-despliegue/resultado-final.json`.


## Datos de validaci?n y capturas

Se conservaron cinco registros identificados `E4_VALIDACION` para las pruebas manuales: cuatro en sede `8195786704` y uno en sede `8195786705`. Consultar primero esas sedes para generar tr?fico y renovar la cach?. La gu?a exacta de capturas est? en `../EVIDENCIAS/equipo4-despliegue/CAPTURAS.txt`. No contiene contrase?as.

Scripts de validaci?n en `scripts/`, sin dependencias Python externas. El perfil de integraci?n se ejecuta en un contenedor Maven temporal, en la red del proyecto, con una base MySQL separada y una base l?gica Redis vac?a. El proceso no publica puertos ni altera registros existentes del backend. Las evidencias guardan los comandos y respuestas con secretos redactados.

Comprobaci?n final: cinco servicios activos, 39/39 verificaciones funcionales y de observabilidad aprobadas. Healthcheck Redis evita AUTH cuando la contrase?a est? vac?a. La base MySQL exclusiva de integraci?n qued? sin registros y Redis DB 15 qued? vac?a; no se borraron vol?menes.


## Verificar la seleccion de sedes

Abrir http://localhost:4173 y recargar con Ctrl+F5. Elegir una sede por ID y nombre consulta su inventario. En registro, seleccionar sede existente autocompleta los tres datos en solo lectura; cambiar a sede nueva habilita sus campos. Tras registrar se refrescan catalogo e inventario. Si hay mas de 100 sedes, usar Cargar mas sedes.

Pruebas de la mejora: `mvn clean verify`, `npm.cmd run check` y `npm.cmd test` desde frontend; perfil externo `mvn -Pintegration clean verify` con base/Redis de pruebas. La validacion real autorizada se reproduce con `node frontend/scripts/validate-sites.mjs`; crea una sede E4_P09 y dos productos, sin borrar registros. Logs locales ignorados en `.validation/prompt09/`. La comprobacion visual automatizada sigue limitada por indisponibilidad de acceso al navegador.

Resultado Prompt 09: **41 pruebas backend y 15 frontend aprobadas**, mas 10 comprobaciones reales por el proxy. Resumen en `docs/usabilidad-validacion.json`. Solo se reconstruyo la aplicacion; MySQL, Redis, Prometheus y Grafana permanecieron sin reinicios.
