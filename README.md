# AgriCare — Smart Agriculture Leaf Disease Detection and Treatment Recommendation System

AgriCare is an end-to-end Java web application built for farmers, agronomy learners, and engineering demonstrations. Users upload or capture a plant leaf photograph, analyze it with a pretrained MobileNetV2 PlantVillage ONNX image classification model via **ONNX Runtime Java** (with zero Python runtime dependency), inspect prediction confidence and uncertainty warnings, explore cataloged crop diseases, submit contact inquiries, and manage a persistent scan history in **MySQL**.

---

## 1. Problem Statement
Early foliar disease detection is critical to preventing rapid spread of fungal, bacterial, oomycete, and viral infections in crops such as tomato, potato, apple, grape, corn, and pepper. Smallholder growers and students often lack rapid, accessible screening tools paired with structured, non-misleading guidance on symptoms, cultural care, and prevention.

## 2. Project Objectives
- Provide an intuitive, responsive, Apple-inspired glassmorphism web UI with Light and Dark themes.
- Run genuine pure-Java neural network leaf classification using ONNX Runtime Java and a documented pretrained PlantVillage model.
- Clearly distinguish model probability confidence from confirmed agronomic diagnosis, and flag uncertain/unclear inputs rather than forcing unreliable predictions.
- Persist scan records, disease reference catalogs, optional user accounts, and contact submissions in MySQL using JDBC `PreparedStatement`s.
- Enforce strict upload security (magic-byte inspection, MIME checks, size caps, UUID filenames, and non-public storage).

## 3. Features
- **Interactive 3D Hero Landing Page**: Three.js procedural botanical leaf with mouse parallax, floating glassmorphism telemetry cards, and GSAP/CSS scroll reveal animations.
- **Light & Dark Themes**: Persisted user preference with smooth transitions and `prefers-reduced-motion` accessibility support.
- **Leaf Screening Studio (`detect.html`)**: Drag-and-drop upload, file browser, mobile camera capture (`capture="environment"`), WebRTC webcam capture modal, client/server file validation (`JPG`, `JPEG`, `PNG`, `WEBP` up to 10 MB), and crop selector.
- **Detailed Results View (`results.html`)**: Displays uploaded leaf, predicted crop & disease, confidence bar, Top-3 model candidates, health status badge, low-confidence warnings, symptoms, causes, responsible treatment practices, prevention tips, and expert consultation criteria.
- **Disease Explorer (`explore.html`)**: Live search bar, crop filter, health filter, and detail modal backed by MySQL.
- **Scan History (`history.html`)**: Table and grid view toggles, crop filter, disease search, date/confidence sorting, detail links, and scan deletion scoped to session/user ownership.
- **Optional User Accounts (`auth.html`)**: Salted `PBKDF2WithHmacSHA256` registration and sign-in linking anonymous session scans to user accounts.
- **Contact Form (`contact.html`)**: Backend-validated inquiry submission persisted directly in MySQL `contact_messages`.

## 4. Technology Stack
- **Backend**: Java 17, Jakarta Servlets (`jakarta.servlet-api` 6.0.0), JDBC, Maven WAR packaging, Apache Tomcat 10.1.
- **Machine Learning**: ONNX Runtime Java (`com.microsoft.onnxruntime:onnxruntime` 1.19.2), TwelveMonkeys ImageIO WEBP (`3.12.0`).
- **Database**: MySQL 8+ (`com.mysql:mysql-connector-j` 8.4.0).
- **Frontend**: HTML5, CSS3 (Glassmorphism + CSS custom properties), Vanilla ES6 JavaScript, Three.js (`r128`), GSAP (`3.12.5`), Lucide Icons.
- **Testing**: JUnit 5 (`5.11.3`) + H2 In-Memory (`MODE=MySQL`).

## 5. Project Architecture
Layered pure-Java MVC architecture:
- **Controllers (`com.agricare.controller`)**: `DiseaseServlet`, `HistoryServlet`, `ContactServlet`, `UploadServlet`, `AuthServlet`, `HealthServlet`, `AppContextListener`.
- **Services (`com.agricare.service`)**: `DiseaseDetectionService`, `DiseaseInformationService`, `ImageProcessingService`.
- **DAOs (`com.agricare.dao`)**: `DiseaseDAO`, `ScanHistoryDAO`, `ContactDAO`, `UserDAO`.
- **Models (`com.agricare.model`)**: `Disease`, `PredictionResult`, `ScanHistory`, `ContactMessage`, `User`.
- **Utilities (`com.agricare.util`)**: `DBConnection`, `ImageValidator`, `JsonUtil`, `PasswordUtil`, `SessionUtil`.

See [docs/system-architecture.md](docs/system-architecture.md) and [docs/project-report.md](docs/project-report.md) for diagrams and academic documentation.

## 6. Folder Structure
```text
Agricare/
├── config/
│   └── db.properties.example        # External DB config template (never commit secrets)
├── database/
│   └── agricare.sql                 # MySQL schema + 38 PlantVillage class records
├── docs/
│   ├── project-report.md            # College engineering project report
│   └── system-architecture.md       # Layered architecture & data-flow docs
├── models/
│   ├── config.json                  # Exact id2label mapping (38 classes)
│   ├── preprocessor_config.json     # MobileNetV2 resize/crop/normalization config
│   ├── plant_disease_mobilenetv2.onnx # Pretrained ONNX model (via download script)
│   └── README.md                    # Model attribution & tensor contract
├── scripts/
│   ├── download-model.ps1           # Fetches the pretrained ONNX model
│   ├── setup-database.ps1           # Executes database/agricare.sql
│   └── run-local.ps1                # Builds WAR and launches Tomcat 10.1
├── src/
│   ├── main/java/com/agricare/...   # Controllers, Services, DAOs, Models, Utils
│   ├── main/webapp/                 # HTML, CSS, JS, crop assets, WEB-INF/web.xml
│   └── test/java/com/agricare/...   # JUnit 5 tests (ONNX, security, DAOs)
└── pom.xml                          # Maven WAR configuration
```

## 7. Database Configuration
1. Ensure MySQL Server is running (`MySQL2610` / port `3306`).
2. Run the SQL script:
   ```powershell
   .\scripts\setup-database.ps1
   ```
   Or manually in MySQL client:
   ```sql
   SOURCE database/agricare.sql;
   CREATE USER IF NOT EXISTS 'agricare_app'@'localhost' IDENTIFIED BY 'your_strong_local_password';
   GRANT ALL PRIVILEGES ON agricare.* TO 'agricare_app'@'localhost';
   FLUSH PRIVILEGES;
   ```
3. Configure credentials without modifying Java source code:
   - Copy `config/db.properties.example` to `config/db.properties` and set `db.password`, **OR**
   - Set environment variables `AGRICARE_DB_URL`, `AGRICARE_DB_USER`, and `AGRICARE_DB_PASSWORD`.
4. **Optional — Enable Sign in with Google**:
   - Create a Web Application OAuth 2.0 Client ID in Google Cloud Console (`APIs & Services -> Credentials`) and add `http://localhost:8080` to **Authorized JavaScript origins**.
   - Copy `config/oauth.properties.example` to `config/oauth.properties` and set `google.clientId` (or set `AGRICARE_GOOGLE_CLIENT_ID`).

## 8. Model Setup
AgriCare uses the pretrained ONNX model **`onnx-community/mobilenet_v2_1.0_224-plant-disease-identification-ONNX`** (fine-tuned from `google/mobilenet_v2_1.0_224` on the 38-class PlantVillage dataset by `linkanjarad/mobilenet_v2_1.0_224-plant-disease-identification`, upstream reported validation accuracy: `95.41%`, license: `other`).

To download the ONNX weights locally:
```powershell
.\scripts\download-model.ps1
```
If `models/plant_disease_mobilenetv2.onnx` is missing at runtime, AgriCare automatically enters **Demonstration Fallback Mode** (`demoMode: true`) and explicitly informs users that genuine AI inference is unavailable until the ONNX model file is placed in `models/`.

## 9. How to Run the Application
1. Build and run unit/integration tests:
   ```powershell
   mvn clean package
   ```
   Generated WAR location: `target/agricare.war`.
2. Start locally on Apache Tomcat 10.1:
   ```powershell
   .\scripts\run-local.ps1
   ```
3. Open `http://localhost:8080/agricare/` in your browser.

## 10. Screenshots Section
During project presentation, capture and place demonstration screenshots here:
- Homepage (Light & Dark themes, 3D Hero Leaf)
- Leaf Screening Studio (`detect.html`)
- Prediction Result & Confidence Breakdown (`results.html`)
- Disease Explorer & Detail Modal (`explore.html`)
- Scan History (`history.html`)

## 11. Limitations
- Trained on the PlantVillage dataset (predominantly single detached leaves on uniform backgrounds); field photos with cluttered backgrounds, harsh shadows, or multiple overlapping leaves can reduce confidence.
- Visual leaf analysis cannot definitively distinguish abiotic nutrient stress, chemical burn, or early-stage viral infections from similar fungal symptoms.
- Predictions below 45% confidence (or images lacking organic leaf characteristics) are flagged as **Uncertain**.
- Contact form submissions are persisted in MySQL and do not dispatch outbound emails without separate SMTP setup.

## 12. Future Enhancements
- Fine-tune or augment models with real field-background agricultural photography (PlantDoc / FieldPlant).
- Add multi-language localization for regional farmers.
- Optional SMTP email notification integration for contact inquiries.
- Exportable PDF crop health inspection reports.
