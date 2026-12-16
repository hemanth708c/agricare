# PROJECT REPORT
## AgriCare: AI-Based Agriculture Leaf Disease Detection and Treatment Recommendation System

---

## 1. Abstract
Plant diseases pose a persistent threat to crop yield, food quality, and farmer livelihoods. Early visual identification of foliar symptoms is essential, yet access to plant pathologists is often limited in rural agricultural regions. **AgriCare** is a full-stack Java web application that enables farmers and students to upload or capture leaf photographs, perform local neural network inference using **ONNX Runtime Java** (`MobileNetV2` fine-tuned on the 38-class PlantVillage dataset), and obtain structured symptom descriptions, practical cultural care guidance, and prevention strategies. Built with **Java 17, Jakarta Servlets, JDBC, Apache Tomcat 10.1, MySQL, HTML5, CSS3, JavaScript, Three.js, and GSAP**, the system delivers a responsive Apple-inspired glassmorphism interface with Light and Dark themes, strict upload security, uncertainty safeguards, and persistent scan history.

---

## 2. Introduction
Agriculture remains the backbone of global food security, and foliar infections such as Early Blight, Late Blight, Bacterial Spot, Black Rot, and Rust can devastate harvests when undetected. Advances in lightweight convolutional neural networks (such as MobileNetV2) allow rapid image classification on standard CPU hardware without requiring cloud GPU servers or external Python runtimes. AgriCare integrates this capability directly into a clean, maintainable Java Servlet web architecture suitable for real-world demonstration and academic evaluation.

---

## 3. Problem Statement
1. Farmers often detect foliar diseases only after severe canopy damage has occurred.
2. Generic symptom-lookup websites force users to guess technical disease names before reading care instructions.
3. Many student prototypes either rely on slow external Python scripts, hardcode fake predictions, or ignore upload security and uncertainty handling.

---

## 4. Existing System
- **Manual Field Inspection**: Relies on visual experience or waiting for visits from agricultural extension officers.
- **Static Reference Guides**: Require growers to browse large catalogs without automated image screening.
- **Python-Only Prototypes**: Require separate Flask/FastAPI processes alongside web servers, complicating deployment on standard Java Servlet containers like Tomcat.

---

## 5. Proposed System
AgriCare unifies image acquisition, neural inference, disease knowledge lookup, and scan management in a single **Maven WAR** application:
- Pure-Java inference via `com.microsoft.onnxruntime:onnxruntime` with zero runtime Python dependency.
- Exact image preprocessing matching the model's `preprocessor_config.json` (`256` shortest edge resize -> `224x224` center crop -> `[-1, 1]` normalization).
- Explicit uncertainty detection for blurry, low-confidence (`< 45%`), or non-leaf images.
- Responsible treatment guidance that avoids fabricating chemical dosages and recommends locally approved products per official labels and expert consultation.

---

## 6. Software & Hardware Requirements
### Functional Requirements
1. Upload (`JPG`, `JPEG`, `PNG`, `WEBP`) or camera capture of leaf images with client and server validation.
2. Optional crop pre-selection (`Tomato`, `Potato`, `Apple`, `Grape`, `Corn`, `Pepper`, `Other / Unknown`).
3. Disease prediction with confidence percentage, health status indicator, and Top-3 candidate breakdown.
4. Searchable and filterable Disease Explorer backed by MySQL.
5. Session-scoped Scan History with filtering, sorting, detail views, and deletion.
6. Contact inquiry form persisted to MySQL and optional user registration/login.

### Non-Functional Requirements
- Responsive design across desktop, tablet, and mobile viewports.
- Light and Dark themes with accessible contrast and `prefers-reduced-motion` support.
- Secure file validation (magic bytes, MIME check, 10 MB cap, UUID filenames, external storage).
- PreparedStatements for all JDBC SQL queries.

### Software Stack
- JDK 17+, Apache Maven 3.8+, Apache Tomcat 10.1, MySQL 8+, ONNX Runtime Java 1.19.2, Modern Web Browser.

---

## 7. System Design
The system follows a four-tier layered architecture:
1. **Presentation Layer**: HTML5 pages (`index.html`, `detect.html`, `results.html`, `explore.html`, `history.html`, `about.html`, `contact.html`, `auth.html`), Apple-inspired glassmorphism CSS (`styles.css`), Three.js 3D leaf hero (`hero3d.js`), and Fetch API controllers.
2. **Controller Layer**: Jakarta Servlets (`DiseaseServlet`, `HistoryServlet`, `ContactServlet`, `UploadServlet`, `AuthServlet`, `HealthServlet`).
3. **Service Layer**: `ImageProcessingService`, `DiseaseDetectionService`, `DiseaseInformationService`.
4. **Persistence Layer**: `DiseaseDAO`, `ScanHistoryDAO`, `ContactDAO`, `UserDAO` backed by `DBConnection`.

---

## 8. Database Design
Schema defined in `database/agricare.sql`:
1. **`users`**: `id` (PK), `full_name`, `email` (UNIQUE), `password_hash`, `role`, timestamps.
2. **`diseases`**: `id` (PK), `slug` (UNIQUE), `model_label` (UNIQUE), `disease_name`, `crop_name`, `is_healthy`, `severity_level`, `short_description`, `full_description`, `symptoms`, `causes`, `treatment_practices`, `prevention_techniques`, `expert_consultation_guide`, `image_path`. Seeded with 38 PlantVillage classes.
3. **`scan_history`**: `id` (PK), `session_token`, `user_id` (FK -> `users.id`), `disease_id` (FK -> `diseases.id`), `selected_crop`, `predicted_crop`, `predicted_disease`, `model_label`, `confidence`, `health_status`, `low_confidence`, `demo_mode`, `top_predictions_json`, `image_filename`, `original_filename`, `image_mime_type`, `scan_notes`, `created_at`.
4. **`contact_messages`**: `id` (PK), `name`, `email`, `subject`, `message`, `status`, `created_at`.

---

## 9. Implementation Highlights
- **Model Integration**: Pretrained `onnx-community/mobilenet_v2_1.0_224-plant-disease-identification-ONNX` loaded once at servlet context startup via `AppContextListener`.
- **Upload Security**: `ImageValidator` rejects spoofed extensions (e.g., `.txt`/`.exe` renamed to `.jpg`) via binary magic-byte inspection and isolates uploaded files outside `webapp/`.
- **Image Streaming Privacy**: `UploadServlet` checks `session_token` or `user_id` ownership before streaming `/api/uploads/{filename}`.

---

## 10. Testing
- **Unit & Integration Tests (`mvn test`)**:
  - `ImageValidatorTest`: Verifies JPEG/PNG/WEBP magic bytes, spoofed script rejection, executable rejection, and path traversal blocking.
  - `OnnxInferenceTest`: Verifies `[1, 3, 224, 224]` normalization, ONNX Runtime loading (38 classes), and uncertainty flagging on blank non-leaf input.
  - `DatabaseDaoIntegrationTest`: Executes `agricare.sql` in H2 MySQL compatibility mode and validates 38-class querying, scan CRUD + ownership checks, contact persistence, and PBKDF2 authentication.
- **End-to-End Tomcat 10.1 Verification**: Verified WAR deployment, HTTP endpoints, UI navigation, Light/Dark theme switching, invalid upload rejection, live ONNX detection, and responsive layout.

---

## 11. Results
The completed application compiles cleanly to `target/agricare.war`, runs on Apache Tomcat 10.1, executes real MobileNetV2 ONNX predictions in milliseconds on CPU, and renders responsive glassmorphism views across all pages.

---

## 12. Limitations
- Model training data (PlantVillage) favors clean single-leaf photos; complex field clutter may lower accuracy.
- Visual screening cannot substitute for laboratory pathogen assays.
- Outbound SMTP email notification is outside local scope (contact inquiries are logged in MySQL).

---

## 13. Future Scope
- Field-collected multi-leaf object detection (e.g., YOLO-based region cropping prior to classification).
- Multilingual voice/text guidance for regional farming communities.
- Agronomist review workflow and seasonal outbreak heatmaps.

---

## 14. Conclusion
AgriCare demonstrates how modern deep learning models can be responsibly embedded into a pure Java Servlet + MySQL web application with commercial-grade UI/UX, strong security hygiene, and honest handling of model confidence and limitations.
