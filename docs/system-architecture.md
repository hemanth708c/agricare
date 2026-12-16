# AgriCare System Architecture

## 1. Overview
AgriCare follows a clean, layered **Model–View–Controller (MVC) + Service + DAO** architecture deployed as a single Maven WAR (`agricare.war`) on **Apache Tomcat 10.1** (Jakarta EE 10 / Servlet 6.0) with **Java 17**, **ONNX Runtime Java**, and **MySQL**.

```mermaid
flowchart LR
    Browser["Browser UI (HTML5 / CSS3 / JS / Three.js)"] -->|"HTTPS / Fetch Multipart & JSON"| Tomcat["Apache Tomcat 10.1 Servlets"]
    Tomcat -->|"Validate & Save"| Storage["External Uploads Directory"]
    Tomcat -->|"Image Tensor [1,3,224,224]"| ONNX["DiseaseDetectionService (ONNX Runtime Java)"]
    ONNX -->|"38-Class Logits"| Info["DiseaseInformationService"]
    Tomcat -->|"PreparedStatements"| MySQL[("MySQL Database")]
    Info --> MySQL
```

## 2. Backend Layers
| Layer | Package | Responsibility |
|---|---|---|
| **Controllers** | `com.agricare.controller` | HTTP request parsing, multipart upload reception, session cookie management, JSON response formatting, access control on uploaded files. |
| **Services** | `com.agricare.service` | Image decoding & preprocessing (`ImageProcessingService`), ONNX Runtime lifecycle & inference (`DiseaseDetectionService`), disease knowledge mapping (`DiseaseInformationService`). |
| **Data Access (DAO)** | `com.agricare.dao` | Parameterized `PreparedStatement` queries for `diseases`, `scan_history`, `contact_messages`, and `users`. |
| **Models** | `com.agricare.model` | Domain POJOs serialized cleanly via Gson (`Disease`, `PredictionResult`, `ScanHistory`, `ContactMessage`, `User`). |
| **Utilities** | `com.agricare.util` | Externalized JDBC configuration (`DBConnection`), binary magic-byte validation & path-traversal protection (`ImageValidator`), PBKDF2 hashing (`PasswordUtil`), session tokens (`SessionUtil`). |

## 3. ML Inference Pipeline (`DiseaseDetectionService` + `ImageProcessingService`)
1. **Binary Validation**: `ImageValidator` inspects file size (max 10 MB), MIME headers, and binary magic bytes (`FF D8 FF` JPEG, `89 50 4E 47` PNG, `RIFF....WEBP` WEBP). Files are assigned UUID names and stored outside `webapp/`.
2. **Decoding & Quality Check**: `ImageProcessingService` decodes pixels with `ImageIO` (including TwelveMonkeys WEBP), enforces minimum `32x32` dimensions, and calculates luminance variance and organic foliage hue ratio.
3. **Model Preprocessing**: Matches `models/preprocessor_config.json` exactly:
   - Shortest edge resized to `256px` (bicubic interpolation).
   - Center cropped to `224 x 224`.
   - Converted to `[1, 3, 224, 224]` `float32` NCHW tensor normalized via `(pixel / 255.0 - 0.5) / 0.5`.
4. **ONNX Execution**: `OrtSession` evaluates `pixel_values` -> `logits` (`[1, 38]`).
5. **Post-Processing & Guardrails**:
   - Numerically stable Softmax produces class probabilities.
   - Top-3 predictions are extracted using `models/config.json` `id2label`.
   - Confidence `< 45.0%` or blank/non-leaf heuristics trigger `UNCERTAIN` status (`"We couldn't confidently identify this leaf. Please upload a clearer image."`).
   - If the `.onnx` binary is missing, the system enters a clearly labeled `demoMode: true` fallback rather than fabricating AI predictions.

## 4. Security Controls
- **No Public Direct File Exposure**: Uploaded images live in an external folder and are served only via `/api/uploads/{filename}` after verifying `session_token` or `user_id` ownership in `scan_history`.
- **SQL Injection Prevention**: 100% `PreparedStatement` binding; `ORDER BY` uses an explicit switch whitelist.
- **Credential Hygiene**: Database passwords are never hardcoded in Java source code; resolved via environment variables or external `config/db.properties`.
- **Password Storage**: Salted `PBKDF2WithHmacSHA256` (65,536 iterations) with `MessageDigest.isEqual` constant-time comparison.
