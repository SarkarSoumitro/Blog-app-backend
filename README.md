# The Blog App

`The Blog App` is a Spring Boot REST API for a simple blogging platform with JWT authentication, post management, categories, and tags.

This README is written for the intended completed scope of the project, including `create`, `read`, `update`, and `delete` operations for posts.

## Features

- JWT-based authentication
- Protected and public API routes
- Create and list blog posts
- Full-text search for posts using Elasticsearch
- Filter published posts by category and tag
- View authenticated user's draft posts
- Update and delete posts
- Create and delete categories
- Create and delete tags
- Validation for request payloads
- Global API error handling
- PostgreSQL for main persistence
- H2 configuration for tests

## Tech Stack

- Java 17
- Spring Boot 4
- Spring Web MVC
- Spring Security
- Spring Data JPA
- Spring Data Elasticsearch
- PostgreSQL
- H2 Database
- Elasticsearch
- JWT (`jjwt`)
- MapStruct
- Lombok
- Maven
- Docker Compose

## Architecture

A layered REST API with two data stores. PostgreSQL is the source of truth, and Elasticsearch holds a searchable copy of each post.

```mermaid
flowchart TD
    Client([Client])
    Filter["JwtAuthenticationFilter<br/>sets the authenticated user and userId"]
    Rules["SecurityFilterChain<br/>public and protected routes"]

    subgraph Web["Controllers"]
        AuthC["AuthController"]
        PostC["PostController"]
        CatC["CategoryController"]
        TagC["TagController"]
    end

    Mappers["MapStruct mappers<br/>DTO to domain, entity to DTO"]

    subgraph Services["Services"]
        AuthS["AuthenticationService"]
        UserS["UserService"]
        PostS["PostService"]
        CatS["CategoryService"]
        TagS["TagService"]
    end

    subgraph Repos["Repositories"]
        JPA["JPA repositories<br/>User, Post, Category, Tag"]
        ESR["PostSearchRepository"]
    end

    PG[(PostgreSQL)]
    ES[(Elasticsearch<br/>posts index)]

    Client --> Filter --> Rules
    Filter -->|validate token| AuthS
    Rules --> AuthC & PostC & CatC & TagC

    PostC & CatC & TagC -.-> Mappers
    AuthC --> AuthS
    PostC --> PostS & UserS
    CatC --> CatS
    TagC --> TagS
    PostS --> CatS & TagS

    AuthS & UserS & PostS & CatS & TagS --> JPA --> PG
    PostS -->|index, delete, search| ESR --> ES
```

`AuthenticationService` reaches the user table through Spring Security's `AuthenticationManager` and `BlogUserDetailsService`. `ErrorController` is a `@ControllerAdvice` that turns exceptions from any controller into a consistent JSON response.

### Package layout

```text
com.example.The.blog.app
|- config              Security rules, password encoder, seeded test user
|- controller          REST endpoints and ErrorController
|- domain              PostStatus and service-level request objects
|  |- documents        PostDocument (Elasticsearch)
|  |- dtos             API request and response models
|  `- entities         User, Post, Category, Tag (JPA)
|- mappers             MapStruct interfaces
|- repositories        JPA repositories
|  `- search           PostSearchRepository (Elasticsearch)
|- security            JWT filter and user details
`- services            Service interfaces
   `- impl             Service implementations
```

### Creating and searching posts

```mermaid
sequenceDiagram
    actor C as Client
    participant F as JwtAuthenticationFilter
    participant P as PostController
    participant S as PostService
    participant PG as PostgreSQL
    participant ES as Elasticsearch

    Note over C,ES: Create a post
    C->>F: POST /api/v1/posts with Bearer token
    F->>PG: Load user named in token
    F->>P: Forward request with userId
    P->>S: createPost(user, request)
    S->>PG: Load category and tags
    S->>S: Calculate reading time
    S->>PG: Save post
    S->>ES: Index id, title, content and status
    P-->>C: 201 Created

    Note over C,ES: Search posts
    C->>P: GET /api/v1/posts/search?query=...
    P->>S: searchPosts(query)
    S->>ES: Match title or content
    P-->>C: 200 with matching documents
```

### Data model

```mermaid
erDiagram
    USERS ||--o{ POSTS : "writes"
    CATEGORIES ||--o{ POSTS : "groups"
    POSTS }o--o{ TAGS : "post_tags"

    USERS {
        uuid id PK
        string email UK
        string password "hashed"
        string name
        datetime createdAt
    }
    POSTS {
        uuid id PK
        string title
        text content
        enum status "DRAFT or PUBLISHED"
        int readingTime "minutes"
        uuid author_id FK
        uuid category_id FK
        datetime createdAt
        datetime updatedAt
    }
    CATEGORIES {
        uuid id PK
        string name
    }
    TAGS {
        uuid id PK
        string name UK
    }
```

### Design decisions

- **Authentication is stateless.** Tokens are signed with HS256 and last 24 hours. The filter loads the user on each request and exposes `userId` as a request attribute for controllers.
- **Listing and searching use different stores.** Category and tag filters query PostgreSQL; keyword search queries only Elasticsearch and returns `PostDocument` objects.
- **The search index is updated synchronously.** Creating, updating or deleting a post also writes to Elasticsearch in the same request. The two stores do not share a transaction, so a failure between the writes can leave them out of sync.
- **API models are separate from entities.** Controllers accept and return DTOs, except for search results.

## API Modules

### Authentication

- Login with email and password
- Receive a JWT token for protected routes

### Posts

- List all published posts
- Search posts by keyword (Full-text search in title and content)
- Filter posts by `categoryId` and `tagId`
- View current user's drafts
- Create a post as draft or published
- Update an existing post
- Delete a post

### Categories

- List all categories
- Category response includes published `postCount`
- Create a category
- Delete a category if no posts are attached

### Tags

- List all tags
- Tag response includes published `postCount`
- Create tags in bulk
- Reuse existing tags if names already exist
- Delete a tag if no posts are attached

## Security

The API uses JWT authentication.

Public routes:

- `POST /api/v1/auth/login`
- `GET /api/v1/posts`
- `GET /api/v1/posts/search`
- `GET /api/v1/posts/{id}`
- `GET /api/v1/categories`
- `GET /api/v1/tags`

Protected routes require:

```http
Authorization: Bearer <your-jwt-token>
```

## Default Local User

On startup, the application seeds a local test user if it does not already exist:

- Email: `user@test.com`
- Password: `password`

Use this account to log in locally and test protected endpoints.

## Database Configuration

The default application configuration uses PostgreSQL:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/postgres
spring.datasource.username=postgres
spring.datasource.password=admin123
spring.jpa.hibernate.ddl-auto=update
```

Test configuration uses in-memory H2.

## Running the Project

### 1. Start PostgreSQL with Docker Compose

```bash
docker compose up -d
```

This starts:

- PostgreSQL on `localhost:5432`
- Elasticsearch on `localhost:9200`
- Adminer on `http://localhost:8888`

### 2. Run the Spring Boot app

On Windows:

```bash
mvnw.cmd spring-boot:run
```

On macOS/Linux:

```bash
./mvnw spring-boot:run
```

The API will run on:

```text
http://localhost:8080
```

## Running Tests

```bash
mvnw.cmd test
```

## Authentication Flow

### Login

`POST /api/v1/auth/login`

Example request:

```json
{
  "email": "user@test.com",
  "password": "password"
}
```

Example response:

```json
{
  "token": "your-jwt-token",
  "expiresIn": 86400
}
```

## Main Endpoints

### Auth

- `POST /api/v1/auth/login`

### Posts

- `GET /api/v1/posts`
- `GET /api/v1/posts/search?query={keyword}`
- `GET /api/v1/posts?categoryId={uuid}`
- `GET /api/v1/posts?tagId={uuid}`
- `GET /api/v1/posts?categoryId={uuid}&tagId={uuid}`
- `GET /api/v1/posts/{id}`
- `GET /api/v1/posts/drafts`
- `POST /api/v1/posts`
- `PUT /api/v1/posts/{id}`
- `DELETE /api/v1/posts/{id}`

### Categories

- `GET /api/v1/categories`
- `POST /api/v1/categories`
- `DELETE /api/v1/categories/{id}`

### Tags

- `GET /api/v1/tags`
- `POST /api/v1/tags`
- `DELETE /api/v1/tags/{id}`

## Example Payloads

### Create Category

```json
{
  "name": "Java"
}
```

### Create Tags

```json
{
  "names": ["spring", "backend", "jwt"]
}
```

### Create or Update Post

```json
{
  "title": "Getting Started With Spring Boot",
  "content": "This is the full post content...",
  "categoryId": "category-uuid",
  "tagId": ["tag-uuid-1", "tag-uuid-2"],
  "status": "PUBLISHED"
}
```

Supported post statuses:

- `DRAFT`
- `PUBLISHED`

## Validation and Error Handling

The project includes:

- Bean Validation for request DTOs
- Centralized exception handling with consistent JSON responses
- `400` for validation and bad requests
- `401` for invalid login
- `404` for missing resources
- `409` for invalid delete operations or conflicting state
- `500` for unexpected server errors

## Notes

- Reading time is calculated from post content.
- Category and tag responses expose published post counts.
- Tags are many-to-many with posts.
- A category cannot be deleted while posts are still attached.
- A tag cannot be deleted while posts are still attached.

## Current Status

The codebase already includes most of the application layers and wiring for a blog API. This README documents the expected finished version of the project, including post update and delete support.
