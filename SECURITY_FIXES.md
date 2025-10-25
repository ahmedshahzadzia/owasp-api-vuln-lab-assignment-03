# OWASP API Security Top 10 - Security Fixes Report

## Project Overview
This project demonstrates the identification and remediation of vulnerabilities aligned with the OWASP API Security Top 10. The application is a Spring Boot REST API that initially contained intentional security vulnerabilities, which have been systematically fixed.

## Identified Vulnerabilities and Implemented Fixes

### Fix 1: Broken Authentication (API2)
**Vulnerability**: Plaintext password storage and comparison
- Passwords stored in database without hashing
- Password comparison using equals() instead of secure comparison

**Fix Implementation**:
- Added BCrypt password encoder (`BCryptPasswordEncoder`)
- Updated `DataSeeder` to hash passwords during initialization
- Modified login to use `passwordEncoder.matches()` for secure comparison
- Added signup endpoint with automatic password hashing
- **Commit**: `Fix 1: Implement BCrypt password hashing and add signup endpoint`

**Impact**: Prevents password exposure in case of database breach and protects against rainbow table attacks.

---

### Fix 2: Security Misconfiguration (API7)
**Vulnerability**: Overly permissive security configuration
- All GET requests to `/api/**` allowed without authentication
- Weak JWT validation
- Security context not cleared on invalid tokens

**Fix Implementation**:
- Removed `permitAll()` on GET `/api/**` endpoints
- Required authentication for all `/api/**` except `/api/auth/**`
- Properly enforced ADMIN role checks
- Improved JWT filter with strict validation
- Clear security context on invalid JWT tokens
- **Commit**: `Fix 2: Tighten SecurityFilterChain and improve JWT validation`

**Impact**: Prevents unauthorized access to sensitive endpoints and ensures proper authentication.

---

### Fix 3: Broken Object Level Authorization - BOLA (API1) & Broken Function Level Authorization (API5)
**Vulnerability**: Missing ownership checks
- Users could access other users' accounts
- Users could perform transfers on accounts they don't own
- Any user could delete any user account

**Fix Implementation**:
- Added ownership verification in `AccountController` (balance, transfer)
- Added ownership verification in `UserController` (get, delete)
- Restricted list users endpoint to admins only
- Verify current user matches resource owner before operations
- **Commit**: `Fix 3: Enforce ownership and authorization checks in controllers`

**Impact**: Prevents horizontal privilege escalation and unauthorized resource access.

---

### Fix 4: Excessive Data Exposure (API3) & Mass Assignment (API6)
**Vulnerability**: Sensitive data exposure and mass assignment
- Password, role, and isAdmin exposed in API responses
- Clients could set role and isAdmin during user creation
- Internal IDs exposed unnecessarily

**Fix Implementation**:
- Created `UserResponseDTO` excluding password, role, isAdmin
- Created `CreateUserRequestDTO` without role/isAdmin fields
- Created `AccountResponseDTO` excluding ownerUserId
- Created `TransferRequestDTO` with validation
- Updated all controllers to use DTOs
- Server-side always sets role="USER" and isAdmin=false for new users
- **Commit**: `Fix 4 & 6: Implement DTOs to prevent data exposure and mass assignment`

**Impact**: Prevents information disclosure and privilege escalation through mass assignment.

---

### Fix 5: Unrestricted Resource Consumption (API4)
**Vulnerability**: No rate limiting on sensitive operations
- Unlimited login attempts (brute force attacks)
- Unlimited signup attempts (spam/resource exhaustion)
- Unlimited transfer operations

**Fix Implementation**:
- Added Bucket4j dependency for token bucket rate limiting
- Created `RateLimitService` with configurable limits
- Login: 5 attempts per minute per user
- Signup: 3 attempts per hour per identifier
- Transfer: 10 attempts per minute per user
- Returns HTTP 429 (Too Many Requests) when limit exceeded
- **Commit**: `Fix 5: Implement rate limiting with Bucket4j`

**Impact**: Prevents brute force attacks, spam, and resource exhaustion.

---

### Fix 7: Security Misconfiguration (API8)
**Vulnerability**: Weak JWT implementation
- Trivial JWT secret ("secret123")
- Extremely long TTL (30 days)
- No issuer or audience validation
- Deprecated signing method

**Fix Implementation**:
- Strong JWT secret (configurable via environment variable `JWT_SECRET`)
- Reduced TTL from 30 days to 1 hour
- Added issuer and audience claims
- Validate issuer and audience during parsing
- Fixed deprecated `signWith()` using `Keys.hmacShaKeyFor()`
- Use proper `SecretKey` instead of raw byte array
- **Commit**: `Fix 7: Harden JWT implementation`

**Impact**: Prevents token forgery, reduces token exposure window, ensures proper token validation.

---

### Fix 8: Security Misconfiguration (API7)
**Vulnerability**: Excessive error information disclosure
- Full exception class names exposed to clients
- Database error details exposed
- Stack traces included in responses

**Fix Implementation**:
- Added SLF4J logging for server-side error tracking
- Return generic error messages to clients
- Hide exception class names and stack traces
- Detailed errors logged server-side only
- Profile-based error detail (dev mode only)
- Separate handlers for different exception types
- **Commit**: `Fix 8: Reduce error detail exposure in production`

**Impact**: Prevents information leakage that could aid attackers in reconnaissance.

---

## Additional Security Improvements

### Input Validation
- Added `@Valid` annotations on request DTOs
- Added `@NotBlank`, `@Email`, `@DecimalMin` validation constraints
- Validate sufficient balance before transfers
- Reject negative or zero transfer amounts

### Authentication & Authorization
- Consistent authentication checks across all endpoints
- Proper HTTP status codes (401 Unauthorized, 403 Forbidden, 429 Too Many Requests)
- Role-based access control (RBAC) enforcement

---

## Technical Stack
- **Framework**: Spring Boot 3.3.4
- **Security**: Spring Security 6.x
- **Password Hashing**: BCrypt
- **JWT**: JJWT 0.11.5
- **Rate Limiting**: Bucket4j 7.6.0
- **Database**: H2 (in-memory)
- **Build Tool**: Maven

---

## Environment Configuration

### Required Environment Variables (Production)
```bash
# Strong JWT secret (generate with: openssl rand -base64 64)
JWT_SECRET=your-strong-secret-key-here

# Optional: Override default values
JWT_TTL_SECONDS=3600
JWT_ISSUER=your-api-name
JWT_AUDIENCE=your-client-name
```

---

## Security Testing Recommendations

### 1. Authentication Testing
- Test BCrypt password hashing
- Verify rate limiting on login endpoint
- Test JWT expiration
- Verify invalid JWT rejection

### 2. Authorization Testing
- Test BOLA scenarios (accessing other users' resources)
- Test role-based access control
- Verify admin-only endpoints

### 3. Data Exposure Testing
- Verify sensitive fields not in responses
- Test mass assignment attempts
- Verify proper DTO usage

### 4. Rate Limiting Testing
- Test rate limits on login
- Test rate limits on signup
- Test rate limits on transfers

---

## API Endpoints

### Public Endpoints
- `POST /api/auth/signup` - User registration (rate limited)
- `POST /api/auth/login` - User authentication (rate limited)

### Authenticated Endpoints
- `GET /api/users/{id}` - Get user (own data only, or admin)
- `POST /api/users` - Create user
- `GET /api/users/search?q=query` - Search users
- `DELETE /api/users/{id}` - Delete user (own account or admin)
- `GET /api/accounts/mine` - Get own accounts
- `GET /api/accounts/{id}/balance` - Get account balance (ownership verified)
- `POST /api/accounts/{id}/transfer` - Transfer funds (ownership verified, rate limited)

### Admin-Only Endpoints
- `GET /api/users` - List all users
- `GET /api/admin/metrics` - System metrics

---

## Git Repository Structure

### Branches
- `master` - Original vulnerable code
- `fixed-code` - All security fixes applied

### Commit History
Each fix is committed separately with descriptive messages:
1. Initial commit: Vulnerable code
2. Fix 1: BCrypt password hashing
3. Fix 2: Security configuration tightening
4. Fix 3: Ownership enforcement
5. Fix 4 & 6: DTOs and mass assignment prevention
6. Fix 5: Rate limiting
7. Fix 7: JWT hardening
8. Fix 8: Error handling improvement

---

## Remaining Security Considerations

### For Production Deployment
1. Enable HTTPS/TLS for all communications
2. Implement proper CORS configuration
3. Add request/response logging for audit trails
4. Implement account lockout after failed login attempts
5. Add email verification for signup
6. Implement password complexity requirements
7. Add refresh token mechanism
8. Consider implementing MFA (Multi-Factor Authentication)
9. Set up monitoring and alerting
10. Regular security audits and penetration testing

### Database Security
1. Use production-grade database (PostgreSQL, MySQL)
2. Implement database connection pooling
3. Use encrypted connections to database
4. Implement proper database access controls
5. Regular database backups

---

## Compliance and Standards
- OWASP API Security Top 10 (2023)
- Spring Security Best Practices
- JWT Best Current Practices (RFC 8725)
- CWE (Common Weakness Enumeration) alignment

---

## Development Team Notes
- All passwords must use BCrypt with strength 12+
- All endpoints require authentication except `/api/auth/**`
- Always validate ownership before resource operations
- Use DTOs to prevent data exposure
- Apply rate limiting to sensitive operations
- Environment variables for secrets (never hardcode)
- Log security events server-side
- Return generic error messages to clients

---

## References
- [OWASP API Security Top 10](https://owasp.org/www-project-api-security/)
- [Spring Security Documentation](https://spring.io/projects/spring-security)
- [JJWT Documentation](https://github.com/jwtk/jjwt)
- [Bucket4j Documentation](https://github.com/vladimir-bukhtoyarov/bucket4j)

---

**Last Updated**: October 25, 2025
**Project**: OWASP API Vulnerability Lab - Security Fixes
**Status**: All major vulnerabilities addressed
