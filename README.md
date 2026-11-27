# Sistema de gestión de inventarios — Equipo 4

Parcial práctico #3 de Arquitectura de Software — Universidad de Antioquia.

Servicio GraphQL para registrar productos y consultar inventarios por sede, con paginación, caché y frontend.

## Tecnologías

Java 21, Spring Boot 3.5.16, Maven, GraphQL, MySQL 8.4, Redis 7.4, Docker Compose, Prometheus, Grafana y JavaScript (Node.js).

## Ejecución

Requisitos: Git, Docker Desktop en ejecución y Node.js 20 o superior.

**1. Clonar y configurar (PowerShell)**

```powershell
git clone https://github.com/TheMax1270/inventario-graphql.git
cd inventario-graphql
Copy-Item .env.example .env
```

Completar `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD` y `GRAFANA_ADMIN_PASSWORD` en `.env`. Si ya existe una instalación, conservar sus credenciales y volúmenes.

**2. Iniciar los servicios**

```powershell
docker compose up --build -d
```

**3. Iniciar el frontend (otra terminal, desde la raíz del proyecto)**

```powershell
cd frontend
npm.cmd start
```

## Accesos locales

| Servicio | URL |
|---|---|
| Frontend | http://localhost:4173 |
| GraphiQL | http://localhost:28080/graphiql |
| API GraphQL (POST) | http://localhost:28080/graphql |
| Actuator Health | http://localhost:28080/actuator/health |
| Prometheus | http://localhost:29090/targets |
| Grafana | http://localhost:23000/d/inventario-equipo4 |

Grafana utiliza las credenciales definidas en `.env`.

## Documentación

[Ejemplos GraphQL](docs/operaciones.graphql) · [Modelo relacional](docs/modelo-relacional.mmd) · [Diagrama de componentes](docs/componentes.mmd)

La documentación detallada y las evidencias se presentan en el informe del parcial.

## Integrantes

- Max Daniel Pérez Quintero
- Bryan Medrano Ortega
- Daniel David Durango Durango

**Docente:** Diego José Luis Botía Valderrama.
