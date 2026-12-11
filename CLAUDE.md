# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a full-stack Office Automation (OA) system built with a monorepo structure. The backend provides RESTful APIs with Spring Boot 3 + MySQL + Redis, while the frontend is a Vue 3 SPA with Vite, Element Plus, and Pinia for state management.

```
oa/
├── oa-backend/          # Spring Boot 3 backend (port 8989)
├── oa-frontend/         # Vue 3 frontend (dev server port 3000)
└── uploads/             # Runtime file upload directory
```

## Common Development Commands

### Backend (`oa-backend/`)

```bash
cd oa-backend
mvn clean install           # Build the project
mvn spring-boot:run         # Start development server (port 8989)
mvn test                    # Run all tests (JUnit 5, Spring Boot Test, Jqwik)
mvn test -Dtest=ClassName   # Run specific test class
```

### Frontend (`oa-frontend/`)

```bash
cd oa-frontend
pnpm install                # Install dependencies (pnpm-lock.yaml is canonical)
pnpm dev                    # Start Vite dev server (port 3000)
pnpm build                  # Production build to dist/
pnpm preview                # Preview production build
pnpm lint                   # ESLint check and fix
pnpm format                 # Prettier format
pnpm test                   # Run Vitest tests (watch)
pnpm test:ui                # Vitest UI mode
pnpm test:run               # Vitest single run (CI mode)
```

## Architecture

### Backend Architecture

**Layered Architecture:** Controller → Service → Repository

- **Controller Layer** (`controller/`): 30 REST controllers handling HTTP requests
- **Service Layer** (`service/`): Business logic implementation
- **Repository Layer** (`repository/`): JPA data access (Spring Data JPA)
- **Model Layer** (`model/`): 41 JPA entities plus enums/status types with Lombok annotations
- **DTO Layer** (`dto/`): Data transfer objects organized by domain (worktime, leave, statistics)

**Security:**
- JWT-based authentication (HttpOnly cookies + Authorization header fallback)
- Spring Security with custom `JwtAuthenticationFilter`
- RBAC authorization with User-Role-Permission model
- JWT validity: 24 hours (86400000ms)
- CORS configured for localhost and private network segments (192.168.*, 10.*)

**Key Packages:**
- `security/`: JWT utilities and Spring Security configuration
- `config/`: Spring configurations (Security, Redis, Jackson, Web, etc.)
- `scheduler/`: Scheduled tasks (`@EnableScheduling` enabled)
- `exception/`: Global exception handling
- `converter/`: Entity-DTO converters

### Frontend Architecture

**State Management:**
- **Pinia stores** (`stores/`): User store handles auth state, permissions, and menus
- JWT stored in localStorage for Authorization header fallback
- HttpOnly cookies for primary auth (withCredentials: true)

**Routing & Permissions:**
- **Vue Router 4** with lazy-loaded route components
- Route-level authentication via `meta.requiresAuth`
- `routePermissionMap` in router config for permission-based access control
- Custom `v-permission` directive for UI element visibility control

**HTTP Client** (`utils/axios.js`):
- Custom Axios instance with 5-minute timeout
- Dynamic base URL resolution (supports external IP access in dev)
- Authorization header fallback for cross-origin scenarios
- Global error handling with 401/403 login redirect

**Component Organization:**
- `components/`: Reusable components (BaseTable, FileUpload, PersonnelSelector)
- `components/finance/`: Finance-specific components
- `layouts/`: Layout components (MainLayout)
- `views/`: 40+ page components (51 routes)

**Styling:**
- Modular CSS in `styles/` (variables, global, components, animations)
- Sass for CSS preprocessing
- ESLint + Prettier for code formatting (120 char width, single quotes, 2-space tabs)

## Key Configuration

### Backend Configuration

**Main Config** (`src/main/resources/application.yml`):
- Server port: 8989 (override via `SERVER_PORT`)
- MySQL/Redis connection injected via env vars (`DB_HOST`, `DB_PASSWORD`, `REDIS_HOST`, etc.); defaults to localhost
- Real credentials go in gitignored `application-local.yml` (activate with `--spring.profiles.active=local`)
- JPA DDL auto-update mode
- File upload limit: 50MB
- JWT secret via `JWT_SECRET` env var (dev-only default provided)

**Main Class:** `com.example.simpleoa.SimpleOaApplication`

### Frontend Configuration

**Environment Variables** (`.env`, `.env.development`, `.env.production`):
- `VITE_API_BASE_URL`: API base URL (default: http://localhost:8989)
- `VITE_API_TIMEOUT`: Request timeout in milliseconds (default: 300000)
- `VITE_DEV_SERVER_PORT`: Dev server port (default: 3000)

**Vite Config:**
- Path alias: `@` → `src/`
- Proxy: `/api` and `/uploads` → `http://127.0.0.1:8989` (override via `VITE_DEV_PROXY_TARGET`)
- Vitest environment: happy-dom

## Business Domains

The system covers four main business areas:

1. **OA Management**: Work time records, leave requests, business trips, reimbursements
2. **Project Management**: Projects, tasks, outsourcing, contracts, payments, budgets, performance bonuses
3. **Enterprise Management**: Users, roles, permissions, notifications, announcements, system config
4. **System Features**: Authentication, file upload/download, Excel export (Apache POI), dashboard statistics

## Code Style

- **Java**: Standard Java conventions (PascalCase classes, camelCase methods/fields), Lombok for boilerplate reduction
- **JavaScript/Vue**: Vue 3 Composition API with `<script setup>`, modular organization
- **Formatting**: Run `pnpm lint` and `pnpm format` before committing frontend changes

## Testing

- **Backend**: JUnit 5, Spring Boot Test, Jqwik for property-based testing
- **Frontend**: Vitest with Vue Test Utils and Happy DOM

## Security Considerations

**Sensitive Data:** Never commit real credentials. Use environment variables or the gitignored `application-local.yml` for database passwords, JWT secrets, and Redis passwords.

**File Upload:** Files are stored in `/uploads/` directory with 50MB size limit.

## Port Configuration

- Backend API: 8989
- Frontend Dev Server: 3000
- MySQL: 3306 (default)
- Redis: 6379 (default)
