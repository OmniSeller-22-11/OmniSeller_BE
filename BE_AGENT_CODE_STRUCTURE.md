# AGENT_CODE_STRUCTURE.md — OmniSeller Backend

## 1. Purpose

These rules guide AI coding agents working on this Spring Boot project. The application uses **Layered Architecture + Package by Feature**: the familiar N-layer flow (controller → service → repository) lives *inside each feature package*. This is one deployable monolith application. Read this file before every task.

## 2. Root Package

`omniseller.omniseller_be`

## 3. Feature Packages (12 total, do not add new ones without explicit permission)

| Package | Tables | Scope |
|---|---|---|
| auth | user_account, refresh_token | Register, login, JWT, token rotation, logout |
| workspace | workspace, membership, permission | Workspace CRUD, invite staff, RBAC matrix |
| billing | plan, subscription | Plan listing, subscribe, upgrade/downgrade, AI quota counter |
| shop | shop, sync_job | Channel OAuth connect, sync scheduling, token refresh |
| product | product, product_listing, cost_profile | Product CRUD, channel listing, pricing analysis |
| order | order_header, order_line | Read-only order sync and display |
| ads | ad_campaign | Campaign CRUD, ROAS calculation |
| promotion | promotion, promotion_product | Voucher/flash-sale CRUD, profit impact simulation |
| content | content_check, rule_pack | Content compliance check (5 fixed criteria) |
| ai | ai_interaction, ai_reminder | AI chat (highlight → ask), proactive reminders |
| audit | audit_log, change_request | Activity log, preview-confirm-apply flow |
| common | (no entities) | Shared: config, security, exception, DTO, service interfaces, util |

## 4. Layer Structure Inside Each Feature

```
<feature>/
├── controller/
│   └── <Feature>Controller.java
├── service/
│   ├── <Feature>Service.java           ← interface
│   └── impl/
│       └── <Feature>ServiceImpl.java   ← @Service implementation
├── dto/
│   ├── request/
│   │   └── <Feature>Request.java       ← Jakarta Validation annotations
│   └── response/
│       └── <Feature>Response.java      ← Java record, no validation
├── entity/
│   └── <Entity>.java                   ← @Entity, @Getter @Setter @NoArgsConstructor @AllArgsConstructor (NO @Data)
├── repository/
│   └── <Entity>Repository.java         ← extends JpaRepository
├── mapper/
│   └── <Feature>Mapper.java            ← MapStruct @Mapper(config = MapStructConfig.class)
└── enums/
    └── <EnumName>.java                 ← matches CHECK constraints in SQL schema
```

Create sub-packages only when needed. Do not create empty packages for symmetry.

## 5. Mandatory Rules

### Service Interface + Implementation
- Every service MUST have an interface in `service/` and implementation in `service/impl/`.
- Implementation class name: `<Name>ServiceImpl.java`, annotated `@Service`.
- Controllers and other services inject the **interface**, never the implementation.
- Use constructor injection (final fields). No `@Autowired` field injection.

### Controller Rules
- Controllers handle HTTP routing, request validation, response mapping ONLY.
- Controllers call service interfaces. NEVER inject or call repositories directly.
- Return `ApiResponse<T>` wrapper for all endpoints.
- Use `@Valid` on request body parameters.

### Entity Rules
- Use `@Getter @Setter @NoArgsConstructor @AllArgsConstructor`. NEVER `@Data` on entities.
- All relationships: `@ManyToOne(fetch = FetchType.LAZY)`. No `@OneToMany` unless explicitly justified (e.g., OrderHeader → OrderLine).
- JSONB columns: `@JdbcTypeCode(SqlTypes.JSON)` with `List<String>` or `Map<String, Object>`.
- Money (VND): `Long` type (NUMERIC(12,0) in SQL, no decimals).
- Timestamps: `Instant` (not LocalDateTime). Dates: `LocalDate`.

### DTO Rules
- Use Java `record` for DTOs (immutable).
- Request DTOs: Jakarta Validation (`@NotBlank`, `@NotNull`, `@Positive`, `@Email`, `@Size`...).
- Response DTOs: no validation annotations.
- Never expose entity directly as API response.

### Mapper Rules
- Use MapStruct with `@Mapper(config = MapStructConfig.class)`.
- Spring component model (generates `@Component` implementation).
- Methods: `toResponse(Entity)`, `toEntity(Request)`, `updateEntity(Request, @MappingTarget Entity)`.

### Exception Handling
- Use project exceptions: `NotFoundException`, `BadRequestException`, `ForbiddenException`, `FeatureNotAvailableException`, `QuotaExceededException`.
- `GlobalExceptionHandler` handles all exceptions centrally. Do not catch and re-wrap in controllers.

### Feature Gating
- Before accessing a gated feature, call `featureGateService.requireFeature(workspaceId, "featureCode")`.
- Feature codes: `product`, `content_check`, `pricing`, `report`, `ads`, `promotion`.
- AI quota: call `featureGateService.consumeAiQuota(workspaceId)` before each AI interaction.

### Cross-Feature Calls
- A feature may call another feature's service **interface**.
- Never access another feature's repository, entity internals, or implementation class.
- No circular dependencies between features.

## 6. No Hard-Coded Values

Use `application.properties` or `@ConfigurationProperties` for: URLs, credentials, API keys, TTLs, quota limits, fee percentages. Use constants or enums for stable domain values.

## 7. No Comments in Code

Do not add inline comments, block comments, JavaDoc, TODO/FIXME, or commented-out code. Express intent with clear names and small methods.

## 8. API Convention

- Base path: `/api/<feature>/...`
- Auth endpoints: `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout`
- Standard CRUD: `GET /api/products`, `GET /api/products/{id}`, `POST /api/products`, `PUT /api/products/{id}`, `DELETE /api/products/{id}`
- All responses wrapped in `ApiResponse<T>`.
- Pagination: `?page=0&size=10` → returns `PageResponse<T>`.

## 9. Database

- Schema managed by Flyway: `src/main/resources/db/migration/V1__init_schema.sql`.
- `spring.jpa.hibernate.ddl-auto=validate` (Hibernate validates, does not create/alter tables).
- Never modify V1 migration after it runs. Create V2, V3... for changes.

## 10. Auth Flow

- Register: create UserAccount → Workspace → Membership(OWNER) → 4 Permissions → Subscription(Standard) → issue tokens.
- Login: verify credentials via AuthProvider interface → find Membership → issue tokens.
- Access token: JWT, 15 min TTL. Refresh token: random UUID, SHA-256 hashed in DB, 30 day TTL.
- Token rotation: each refresh invalidates old token and issues new pair.
- Logout: delete refresh_token row.
- `@CurrentUser JwtClaims` annotation resolves authenticated user in controller methods.
