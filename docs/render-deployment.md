# Deploying AgriCare on Render

AgriCare includes a production `Dockerfile` (multi-stage Maven + Apache Tomcat 10.1 + automatic PlantVillage ONNX download) and a `render.yaml` Blueprint.

## Prerequisites
1. **GitHub Repository**: Push this project to GitHub (`config/db.properties`, `config/oauth.properties`, `.tools/`, and `models/*.onnx` are excluded by `.gitignore`).
2. **Managed Cloud MySQL Database**: Render provides PostgreSQL natively, so provision a cloud MySQL 8+ database (for example **Aiven for MySQL**, **TiDB Cloud**, or **Railway MySQL**) and import `database/agricare.sql`.
3. **Google OAuth Web Client ID**: From Google Cloud Console (`APIs & Services -> Credentials`).

## Step-by-Step Render Deployment
1. Push the repository to GitHub:
   ```powershell
   git init
   git add .
   git commit -m "Deploy AgriCare to Render"
   git branch -M main
   git remote add origin https://github.com/<your-username>/agricare.git
   git push -u origin main
   ```
2. In the [Render Dashboard](https://dashboard.render.com/), click **New + -> Blueprint** (or **New + -> Web Service** -> select your GitHub repo and **Docker** runtime).
3. Set the required Environment Variables in Render:
   - `AGRICARE_DB_URL`: `jdbc:mysql://<host>:<port>/<db-name>?sslMode=REQUIRED&serverTimezone=UTC`
   - `AGRICARE_DB_USER`: `<your-db-user>`
   - `AGRICARE_DB_PASSWORD`: `<your-db-password>`
   - `AGRICARE_GOOGLE_CLIENT_ID`: `<your-google-client-id>.apps.googleusercontent.com`
   *(Note: On startup, `DatabaseInitializer` automatically creates missing tables and seeds the 38 PlantVillage diseases inside your target MySQL database idempotently if empty, without modifying existing rows.)*
4. Deploy and verify `/api/health` returns HTTP `200` with `"status": "UP"`, `"modelLoaded": true`, and `"databaseConnected": true` (`/api/health` returns `503 DEGRADED` whenever DB or ML model is unavailable).
5. Copy your live Render URL (e.g., `https://agricare-fzfo.onrender.com`) and add it to **Authorized JavaScript origins** on your Google Cloud OAuth 2.0 Client ID so **Sign in with Google** works on your live domain.
