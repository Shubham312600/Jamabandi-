# Jamabandi Firestore Security Specification

## 1. Data Invariants

1. **Strict Ownership Isolation**: Every document lives under `/users/{userId}/...` and carries an immutable `ownerId` matching both the path wildcard `userId` and `request.auth.uid`.
2. **Verified Email Gate**: Every authenticated read/write requires `request.auth != null && request.auth.token.email_verified == true`.
3. **No Cross-User List Scraping**: Every `allow list` verifies both `isVerifiedOwner(userId)` and `resource.data.ownerId == request.auth.uid`.
4. **Compact Metadata Only**: No base64 PDF blobs or unbounded arrays are permitted. `tags` is strictly capped at `<= 10` entries.
5. **Temporal Integrity**: `createdAt == request.time` on create; `updatedAt == request.time` on create and update; `createdAt` and `ownerId` are immutable on update.
6. **Path & Payload Hardening**: Document IDs must match `^[a-zA-Z0-9_\-]+$` and be `<= 128` chars. All strings have explicit `.size()` caps.

## 2. The "Dirty Dozen" Attack Payloads (All Must Return `PERMISSION_DENIED`)

1. **Unauthenticated read** of `/users/u1/records/r1`.
2. **Cross-user get** where `auth.uid = "u2"` reads `/users/u1/records/r1`.
3. **Unverified email write** where `auth.token.email_verified = false` creates `/users/u1/records/r1`.
4. **Identity spoofing on create** where `auth.uid = "u1"` writes `ownerId: "u2"` into `/users/u1/records/r1`.
5. **Shadow/ghost field on create** adding `isAdmin: true` to `SavedRecordMeta`.
6. **Owner reassignment on update** changing `ownerId` from `"u1"` to `"u2"`.
7. **Timestamp forgery on create** setting `createdAt` to a client timestamp instead of `request.time`.
8. **Immutable `createdAt` overwrite on update**.
9. **Path ID poisoning** using a 150-character or invalid-character (`r1$bad`) document ID.
10. **Unbounded array attack** passing `tags` with 11+ elements.
11. **Value poisoning on update** setting `title` to a boolean or a 250-character string.
12. **Cross-user list query** where `auth.uid = "u2"` queries `/users/u1/driveLinks`.
