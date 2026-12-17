# HTTP contracts

Local interactive documentation is available at /swagger-ui/index.html and JSON at /v3/api-docs. Send Authorization with a Bearer token on protected requests. Routes retain the original /api prefix.

| Method and path | Contract |
|---|---|
| POST /api/users/register | JSON name, email, password and optional about. Returns 201 with a server-assigned ROLE_USER. |
| POST /api/users/login | JSON username (email) and password. Returns message and token. |
| POST /api/users/logout | Revokes all account sessions. Sign in again after email or password changes. |
| GET, PUT /api/users/{id} | Authenticated read. Owner or admin update with name, email, optional about and optional password. Passwords never appear in responses. |
| GET /api/users/ and DELETE /api/users/{id} | Admin only. |
| GET /api/categories/ and GET /api/categories/{id} | Public. POST collection and PUT or DELETE by ID require admin. |
| POST /api/user/{userId}/category/{categoryId}/posts | Own ID only. Form fields postTitle, content and optional image. |
| GET /api/posts and GET /api/category/{categoryId}/posts | Public. pageNumber starts at zero, pageSize 1–100, sortBy postId, postTitle or creationDate, sortDir asc or desc. Retains lastpage. |
| GET /api/user/{userId}/posts | Authenticated author listing. |
| GET /api/posts/search | Public keyword, page and size. Retains Spring Page JSON. |
| GET, PUT, DELETE /api/posts/{id} | Public read. Owner or admin writes. PUT accepts postTitle and content. |
| POST /api/posts/image/upload/{postId} | Owner or admin. Multipart image, JPEG or PNG, 10 MiB and 12 million pixels maximum. |
| GET /api/posts/images/{imageName} | Public media. |
| GET, POST /api/posts/{postId}/comments | Public read. Authenticated creation with JSON content up to 255 characters. |
| DELETE /api/comment/{commentId} | Comment owner or admin. |
| GET /api/dashboard | Admin totals, category and author counts. |

Errors carry status, message, success=false and errors keyed by invalid field where available. Invalid tokens return 401, including on public paths if sent. Omit expired credentials when logging in. There is no refresh route. Token format changed and previously issued tokens must be replaced.
