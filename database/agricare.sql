-- ============================================================================
-- AgriCare: AI-Based Agriculture Leaf Disease Detection & Treatment System
-- MySQL 8+ Database Schema & Initial Seed Data
-- ============================================================================

CREATE DATABASE IF NOT EXISTS agricare
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE agricare;

-- ----------------------------------------------------------------------------
-- 1. USERS TABLE (Optional registration & authentication module)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL,
    password_hash VARCHAR(255) NULL,
    auth_provider VARCHAR(32) NOT NULL DEFAULT 'LOCAL',
    google_sub VARCHAR(128) NULL,
    role VARCHAR(40) NOT NULL DEFAULT 'FARMER',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT uq_users_google_sub UNIQUE (google_sub),
    CONSTRAINT chk_users_provider CHECK (auth_provider IN ('LOCAL', 'GOOGLE')),
    CONSTRAINT chk_users_role CHECK (role IN ('FARMER', 'STUDENT', 'AGRONOMIST', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 2. DISEASES TABLE (Reference catalog aligned with PlantVillage 38 classes)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS diseases (
    id INT AUTO_INCREMENT PRIMARY KEY,
    slug VARCHAR(120) NOT NULL,
    model_label VARCHAR(160) NOT NULL,
    disease_name VARCHAR(140) NOT NULL,
    crop_name VARCHAR(80) NOT NULL,
    is_healthy TINYINT(1) NOT NULL DEFAULT 0,
    severity_level VARCHAR(24) NOT NULL DEFAULT 'MODERATE',
    short_description VARCHAR(320) NOT NULL,
    full_description TEXT NOT NULL,
    symptoms TEXT NOT NULL,
    causes TEXT NOT NULL,
    treatment_practices TEXT NOT NULL,
    prevention_techniques TEXT NOT NULL,
    expert_consultation_guide TEXT NOT NULL,
    image_path VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_diseases_slug UNIQUE (slug),
    CONSTRAINT uq_diseases_model_label UNIQUE (model_label),
    CONSTRAINT chk_diseases_severity CHECK (severity_level IN ('HEALTHY', 'LOW', 'MODERATE', 'HIGH'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_diseases_crop ON diseases (crop_name);
CREATE INDEX idx_diseases_healthy ON diseases (is_healthy);
CREATE INDEX idx_diseases_name ON diseases (disease_name);

-- ----------------------------------------------------------------------------
-- 3. SCAN HISTORY TABLE (Persistent scan records scoped by session or user)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS scan_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_token VARCHAR(64) NOT NULL,
    user_id BIGINT NULL,
    disease_id INT NULL,
    selected_crop VARCHAR(80) NOT NULL DEFAULT 'Other / Unknown',
    predicted_crop VARCHAR(80) NOT NULL,
    predicted_disease VARCHAR(160) NOT NULL,
    model_label VARCHAR(160) NOT NULL,
    confidence DECIMAL(5,2) NOT NULL,
    health_status VARCHAR(24) NOT NULL,
    low_confidence TINYINT(1) NOT NULL DEFAULT 0,
    demo_mode TINYINT(1) NOT NULL DEFAULT 0,
    top_predictions_json TEXT NULL,
    image_filename VARCHAR(255) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    image_mime_type VARCHAR(80) NOT NULL,
    scan_notes VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_scan_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT fk_scan_disease FOREIGN KEY (disease_id) REFERENCES diseases (id) ON DELETE SET NULL,
    CONSTRAINT chk_scan_confidence CHECK (confidence >= 0.00 AND confidence <= 100.00),
    CONSTRAINT chk_scan_status CHECK (health_status IN ('HEALTHY', 'DISEASED', 'UNCERTAIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_scan_session ON scan_history (session_token, created_at DESC);
CREATE INDEX idx_scan_user ON scan_history (user_id, created_at DESC);
CREATE INDEX idx_scan_crop ON scan_history (predicted_crop);
CREATE INDEX idx_scan_created ON scan_history (created_at DESC);

-- ----------------------------------------------------------------------------
-- 4. CONTACT MESSAGES TABLE (Validated user inquiries)
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS contact_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL,
    subject VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'NEW',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_contact_status CHECK (status IN ('NEW', 'REVIEWED', 'ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_contact_created ON contact_messages (created_at DESC);

-- ============================================================================
-- SEED DATA: Supported Crops & PlantVillage Reference Classes (38 Classes)
-- Note: Treatment guidance prioritizes cultural practices and recommends
-- locally approved agricultural inputs following official product labels and
-- consultation with local agricultural extension specialists.
-- ============================================================================

INSERT INTO diseases (
    slug, model_label, disease_name, crop_name, is_healthy, severity_level,
    short_description, full_description, symptoms, causes,
    treatment_practices, prevention_techniques, expert_consultation_guide, image_path
) VALUES
-- APPLE (4)
('apple-scab', 'Apple Scab', 'Apple Scab', 'Apple', 0, 'MODERATE',
 'Fungal leaf and fruit disease causing olive-green to dark brown velvety lesions.',
 'Apple Scab is a widespread fungal disease affecting apple foliage, blossoms, and fruit quality, especially during cool, damp spring weather.',
 'Olive-green to brown circular spots on upper or lower leaf surfaces; velvety texture on young lesions; leaf puckering, yellowing, and premature leaf drop.',
 'Caused by the fungus Venturia inaequalis overwintering in fallen infected leaves and releasing spores during spring rain.',
 'Prune and safely dispose of severely infected leaves and fallen orchard litter; improve canopy airflow; consult a local agronomist regarding locally approved protective fungicides applied strictly per official label guidance.',
 'Rake and compost or remove fallen leaves after autumn leaf fall; choose scab-resistant apple cultivars; prune trees annually to keep the canopy open and dry quickly after rain.',
 'Consult a local agricultural extension specialist if lesions spread rapidly across young fruit or if more than 20% of the canopy shows defoliation early in the season.',
 'assets/images/crops/apple.png'),

('apple-black-rot', 'Apple with Black Rot', 'Black Rot', 'Apple', 0, 'HIGH',
 'Fungal infection producing purple-margined frog-eye leaf spots and fruit rot.',
 'Black Rot affects apple leaves, bark cankers, and ripening fruit, reducing yield and weakening branches if unmanaged.',
 'Small purple flecks enlarging into circular brown lesions with purple borders (frog-eye leaf spot); yellowing and early drop of affected foliage.',
 'Caused by Botryosphaeria obtusa surviving in mummified fruit, dead bark, and branch cankers.',
 'Prune out dead wood, twig cankers, and mummified fruits away from the orchard; sanitize pruning tools between cuts; seek local extension advice on approved orchard management sprays.',
 'Maintain balanced tree nutrition and irrigation; remove mummified fruit from trees and orchard floor; avoid mechanical bark injuries during mowing or pruning.',
 'Seek expert assistance if sunken bark cankers appear on main scaffolds or trunk, or if fruit rot persists across seasons.',
 'assets/images/crops/apple.png'),

('apple-cedar-apple-rust', 'Cedar Apple Rust', 'Cedar Apple Rust', 'Apple', 0, 'MODERATE',
 'Rust fungus creating bright orange-yellow spots on apple leaves.',
 'Cedar Apple Rust is a heteroecious fungal disease requiring both apple (or crabapple) and eastern red cedar/juniper hosts to complete its life cycle.',
 'Bright yellow-orange spots on upper leaf surfaces that enlarge and develop tiny dark fruiting dots; tube-like spore structures may form on the leaf underside.',
 'Caused by Gymnosporangium juniperi-virginianae wind-blown spores traveling from nearby juniper or cedar galls during wet spring days.',
 'Remove nearby juniper galls in late winter where practical; remove heavily spotted foliage on young trees; consult a local extension office for regionally approved rust management timing.',
 'Plant rust-resistant apple varieties; avoid planting apples directly adjacent to ornamental junipers or wild red cedars when possible.',
 'Contact a horticulture advisor if repeated annual defoliation stunts young tree growth.',
 'assets/images/crops/apple.png'),

('apple-healthy', 'Healthy Apple', 'Healthy Leaf', 'Apple', 1, 'HEALTHY',
 'Vibrant, uniform apple foliage showing no visible signs of fungal or bacterial stress.',
 'The analyzed apple leaf exhibits healthy green pigmentation, intact margins, and normal venation without characteristic lesions or mildew.',
 'Uniform leaf coloration, firm turgid texture, absence of necrotic spots, rust pustules, or powdery coating.',
 'Consistent orchard nutrition, adequate soil moisture, and effective preventive canopy care.',
 'No disease treatment is needed. Continue regular monitoring across different parts of the canopy.',
 'Maintain routine pruning for airflow, balanced fertilization, and seasonal orchard sanitation.',
 'Consult an agronomist only if subtle nutrient deficiencies or pest activity appear on other branches.',
 'assets/images/crops/apple.png'),

-- CORN (4)
('corn-gray-leaf-spot', 'Corn (Maize) with Cercospora and Gray Leaf Spot', 'Gray Leaf Spot', 'Corn', 0, 'HIGH',
 'Rectangular tan-to-gray lesions bounded by corn leaf veins.',
 'Gray Leaf Spot is a major foliar fungal disease of maize that reduces photosynthetic leaf area during grain fill under warm, humid conditions.',
 'Narrow rectangular tan, brown, or grayish lesions restricted by parallel leaf veins; lesions may coalesce into large blighted areas.',
 'Caused by Cercospora zeae-maydis surviving in corn residue on the soil surface and splashing onto lower leaves during warm humid weather.',
 'Avoid overhead irrigation late in the day; evaluate hybrid susceptibility; consult an agronomist regarding locally approved foliar management if disease progresses toward the ear leaf before tasseling.',
 'Rotate corn with non-host crops such as soybeans or legumes; manage heavy surface residue where erosion risk allows; select hybrids with strong genetic resistance.',
 'Consult an extension agronomist if lesions reach the ear leaf before or shortly after silking.',
 'assets/images/crops/corn.png'),

('corn-common-rust', 'Corn (Maize) with Common Rust', 'Common Rust', 'Corn', 0, 'MODERATE',
 'Cinnamon-brown powdery pustules scattered on both upper and lower corn leaf surfaces.',
 'Common Rust is a wind-borne fungal disease of maize favored by cool-to-moderate temperatures and high humidity or frequent dew.',
 'Small elongated cinnamon-brown pustules erupting through both upper and lower leaf surfaces, darkening to black late in the season.',
 'Caused by Puccinia sorghi spores carried long distances on wind currents during cool, moist periods (16-23 C).',
 'Monitor progression across the upper canopy; mild infections on field corn rarely warrant intervention, whereas sweet corn growers should consult local extension guidance for approved options.',
 'Plant corn hybrids bred with Rp resistance genes or strong polygenic tolerance; plant early where feasible to avoid peak spore arrival.',
 'Seek specialist advice for high-value sweet corn or seed crops when pustules spread rapidly onto upper leaves.',
 'assets/images/crops/corn.png'),

('corn-northern-leaf-blight', 'Corn (Maize) with Northern Leaf Blight', 'Northern Leaf Blight', 'Corn', 0, 'HIGH',
 'Long cigar-shaped grayish-green to tan lesions along maize leaves.',
 'Northern Corn Leaf Blight can cause significant yield loss when lesions develop on upper leaves before or during pollination.',
 'Elliptical or cigar-shaped grayish-green lesions (2.5 to 15 cm long) turning tan-brown with distinct margins; dark olive spore masses may appear in humid weather.',
 'Caused by Exserohilum turcicum (Setosphaeria turcica) overwintering in infected maize debris and spreading via rain splash and wind.',
 'Assess lesion coverage on the upper third of the plant; consult an agricultural extension officer about regionally approved disease management strategies tailored to crop growth stage.',
 'Rotate away from continuous corn; select hybrids rated highly for Northern Leaf Blight resistance; encourage residue decomposition between seasons.',
 'Consult an agronomist immediately if cigar-shaped lesions appear on upper leaves prior to silking.',
 'assets/images/crops/corn.png'),

('corn-healthy', 'Healthy Corn (Maize) Plant', 'Healthy Leaf', 'Corn', 1, 'HEALTHY',
 'Deep green, intact maize leaf without rust pustules or necrotic blight lesions.',
 'The corn leaf appears vigorous and free from characteristic foliar fungal lesions or streaking.',
 'Rich green blade coloration, smooth leaf margins, and clean parallel veins without tan streaks or pustules.',
 'Sound hybrid selection, balanced nitrogen availability, and favorable growing conditions.',
 'No corrective treatment required. Continue periodic scouting from vegetative stages through grain fill.',
 'Maintain crop rotation, balanced soil fertility, and weed control to minimize foliar humidity.',
 'Consult an agronomist if wilting, nutrient striping, or stem boring appears elsewhere in the field.',
 'assets/images/crops/corn.png'),

-- GRAPE (4)
('grape-black-rot', 'Grape with Black Rot', 'Black Rot', 'Grape', 0, 'HIGH',
 'Reddish-brown circular leaf spots containing tiny black fruiting bodies.',
 'Grape Black Rot is a destructive fungal disease affecting leaves, shoots, and berries, especially during warm, wet spring and early summer weather.',
 'Circular reddish-brown leaf spots with darker margins and pinpoint black pycnidia arranged in rings; berries shrivel into hard black mummies.',
 'Caused by Guignardia bidwellii overwintering in mummified berries and infected canes.',
 'Remove and destroy mummified berries and infected tendrils; prune for open canopy ventilation; consult a viticulture advisor for locally registered protective programs following label directions.',
 'Sanitize the vineyard floor after pruning; train vines to promote rapid drying after rain and morning dew; control weeds beneath the trellis.',
 'Contact a viticulture specialist if cluster infection or shoot lesions appear before bloom.',
 'assets/images/crops/grape.png'),

('grape-esca', 'Grape with Esca (Black Measles)', 'Esca (Black Measles)', 'Grape', 0, 'HIGH',
 'Tiger-stripe interveinal yellowing and reddening on grapevine leaves.',
 'Esca is a complex wood-trunk disease affecting mature grapevines, impairing vascular water transport and fruit quality.',
 'Distinctive tiger-stripe chlorotic or reddish-brown patches between leaf veins, sometimes followed by sudden wilting or spotting on berries.',
 'Associated with wood-colonizing fungi (such as Phaeomoniella and Phaeoacremonium species) entering through large pruning wounds.',
 'Mark affected vines for separate late-winter pruning; remove dead cordons down to healthy wood; consult a viticulture pathologist before making trunk-renewal decisions.',
 'Prune during dry weather; protect large pruning wounds with locally approved wound sealants; sterilize pruning shears between vines showing trunk symptoms.',
 'Always consult a viticulture specialist when trunk-disease symptoms appear, as foliar sprays alone do not cure vascular wood infections.',
 'assets/images/crops/grape.png'),

('grape-leaf-blight', 'Grape with Isariopsis Leaf Spot', 'Leaf Blight (Isariopsis Leaf Spot)', 'Grape', 0, 'MODERATE',
 'Irregular dark brown to reddish leaf blotches leading to premature defoliation.',
 'Grape Leaf Blight (Isariopsis Leaf Spot) typically appears mid-to-late season in humid vineyards, reducing photosynthesis and sugar accumulation.',
 'Irregular brown or reddish-purple patches with diffuse yellow halos, often starting on older basal leaves and coalescing across the blade.',
 'Caused by the fungus Pseudocercospora vitis surviving on fallen leaves and thriving under warm, humid conditions.',
 'Remove severely affected lower leaves around the fruiting zone to improve airflow; consult a local viticulture extension service for approved mid-season control options.',
 'Collect or shred fallen leaves after harvest; manage canopy density through shoot positioning and leaf pulling.',
 'Consult an extension specialist if defoliation occurs before harvest and threatens berry ripening.',
 'assets/images/crops/grape.png'),

('grape-healthy', 'Healthy Grape Plant', 'Healthy Leaf', 'Grape', 1, 'HEALTHY',
 'Clean, lobed grapevine leaf free of tiger-striping, spots, or powdery residue.',
 'The grape leaf shows healthy green coloration and normal structure with no visible foliar disease symptoms.',
 'Even green leaf blade, intact serrations, and clear veins with no necrotic lesions.',
 'Good trellis ventilation, balanced irrigation, and effective vineyard hygiene.',
 'No disease intervention needed. Keep monitoring undersides of leaves during humid weather.',
 'Maintain canopy thinning, timely shoot positioning, and winter sanitation.',
 'Consult a viticulture advisor if berry splitting or uneven veraison appears.',
 'assets/images/crops/grape.png'),

-- PEPPER (2)
('pepper-bacterial-spot', 'Bell Pepper with Bacterial Spot', 'Bacterial Spot', 'Pepper', 0, 'HIGH',
 'Water-soaked lesions turning dark brown and causing leaf yellowing and drop.',
 'Bacterial Spot is a major disease of bell and chili peppers that spreads rapidly in warm, rainy weather or overhead-irrigated fields.',
 'Small water-soaked spots on leaves that turn dark brown to black with greasy margins; heavily spotted leaves turn yellow and drop prematurely.',
 'Caused by Xanthomonas species introduced via contaminated seed, transplants, or crop debris and spread by splashing water and handling.',
 'Avoid working among wet plants; remove and discard heavily infected leaves or isolated plants early; ask a local extension specialist about locally approved copper-based or biological bactericide programs per label rules.',
 'Use certified pathogen-free seed and healthy transplants; switch from overhead sprinklers to drip irrigation; practice a 2-3 year rotation away from peppers and tomatoes.',
 'Consult an extension specialist promptly if spotting spreads rapidly across nursery transplants or young field rows.',
 'assets/images/crops/pepper.png'),

('pepper-healthy', 'Healthy Bell Pepper Plant', 'Healthy Leaf', 'Pepper', 1, 'HEALTHY',
 'Glossy, firm pepper foliage without water-soaked spots or leaf curling.',
 'The bell pepper leaf appears healthy with strong green color and no signs of bacterial lesions or viral mottling.',
 'Smooth, glossy green leaf blade without dark spots, yellow halos, or necrotic edges.',
 'Clean transplant material, drip irrigation, and balanced soil fertility.',
 'No treatment required. Continue inspecting young shoots and leaf undersides weekly.',
 'Avoid wet-foliage handling, control weeds around beds, and rotate solanaceous crops.',
 'Consult a horticultural advisor if blossom-end rot or insect vectors appear.',
 'assets/images/crops/pepper.png'),

-- POTATO (3)
('potato-early-blight', 'Potato with Early Blight', 'Early Blight', 'Potato', 0, 'MODERATE',
 'Dark brown concentric target-ring spots starting on older lower potato leaves.',
 'Potato Early Blight weakens foliage prematurely during tuber bulking, especially on nutrient-stressed or aging plants.',
 'Dark brown circular lesions showing concentric target-like rings surrounded by a yellow chlorotic halo, appearing first on lower leaves.',
 'Caused by Alternaria solani overwintering in soil and plant residue and spreading during warm days with alternating dry and humid periods.',
 'Remove heavily yellowed lower foliage; ensure adequate nitrogen and potassium nutrition; consult a local agronomist for approved protectant schedule options according to product labels.',
 'Plant certified disease-free seed tubers; rotate potatoes out of solanaceous fields for at least 2-3 years; irrigate in the morning so foliage dries quickly.',
 'Consult an extension specialist if lesions move rapidly into the upper canopy before tuber bulking is complete.',
 'assets/images/crops/potato.png'),

('potato-late-blight', 'Potato with Late Blight', 'Late Blight', 'Potato', 0, 'HIGH',
 'Rapidly expanding dark water-soaked blotches with white downy mold in humid weather.',
 'Potato Late Blight is an aggressive oomycete disease capable of destroying entire potato fields within days under cool, wet conditions.',
 'Irregular water-soaked greenish-black lesions on leaves and stems, often bordered by a pale green halo and fuzzy white spore growth on the leaf underside in high humidity.',
 'Caused by Phytophthora infestans spreading rapidly via wind-borne sporangia from infected tubers, cull piles, or neighboring fields.',
 'Isolate and safely destroy heavily infected plants immediately (do not compost); avoid overhead watering; contact a local agricultural officer right away regarding regionally approved late blight management.',
 'Use certified disease-free seed potatoes; destroy volunteer potato plants and cull piles; hill soil over tubers and harvest only after vines have fully died down.',
 'Seek urgent agricultural extension guidance immediately—Late Blight can spread across neighboring farms rapidly.',
 'assets/images/crops/potato.png'),

('potato-healthy', 'Healthy Potato Plant', 'Healthy Leaf', 'Potato', 1, 'HEALTHY',
 'Full green compound potato foliage free from target rings or water-soaked blotches.',
 'The potato leaf shows vigorous, uniform green color with no visible signs of Early or Late Blight.',
 'Healthy leaflets with firm texture and clean margins, free of concentric brown spots or white mold.',
 'Certified seed tubers, proper hilling, and balanced irrigation management.',
 'No treatment needed. Continue scouting especially after cool, rainy, or foggy weather.',
 'Maintain crop rotation, morning irrigation, and weed management.',
 'Consult an agronomist if sudden wilting or stem blackening appears.',
 'assets/images/crops/potato.png'),

-- TOMATO (10 total, including all 6 requested + 4 extra PlantVillage Tomato classes)
('tomato-bacterial-spot', 'Tomato with Bacterial Spot', 'Bacterial Spot', 'Tomato', 0, 'HIGH',
 'Small dark greasy spots on tomato leaves that coalesce and cause yellowing.',
 'Tomato Bacterial Spot damages leaves, stems, and fruit surfaces in warm, wet climates, reducing marketable yield.',
 'Small dark brown-to-black water-soaked spots on leaves, sometimes with yellow halos; older lesions may tear, creating a shot-hole appearance.',
 'Caused by Xanthomonas bacteria surviving on seed, crop residue, and solanaceous weeds, spread by rain splash and pruning.',
 'Prune out severely affected lower leaves only when foliage is completely dry; disinfect stakes and tools; consult an extension advisor for locally approved bactericide options per label instructions.',
 'Start with certified disease-free seed/transplants; use drip irrigation and mulch to minimize soil splash; rotate tomatoes with non-solanaceous crops.',
 'Consult a local agricultural expert if spots spread onto young stems and developing fruit.',
 'assets/images/crops/tomato.png'),

('tomato-early-blight', 'Tomato with Early Blight', 'Early Blight', 'Tomato', 0, 'MODERATE',
 'Brown concentric bullseye lesions on older tomato leaves with yellow halos.',
 'Tomato Early Blight is one of the most common foliar diseases of tomato, gradually defoliating plants from the base upward.',
 'Dark brown circular spots with concentric rings (target-board pattern) encircled by bright yellow tissue on older lower leaves.',
 'Caused by Alternaria solani/Alternaria tomatophila surviving in soil debris and splashing onto lower foliage.',
 'Prune off infected lower leaves up to the first flower cluster; stake and mulch plants; consult an agronomist regarding locally approved protective products following label guidance.',
 'Use organic mulch to block soil splash; space and stake plants for airflow; rotate tomatoes away from potatoes, peppers, and eggplants for 3 years.',
 'Consult an expert if stem collar rot develops near the soil line or defoliation exposes fruit to sunscald.',
 'assets/images/crops/tomato.png'),

('tomato-late-blight', 'Tomato with Late Blight', 'Late Blight', 'Tomato', 0, 'HIGH',
 'Large dark olive-to-black water-soaked leaf blotches spreading rapidly in cool wet weather.',
 'Tomato Late Blight is a fast-moving oomycete disease that causes severe blight on leaves, stems, and green fruit.',
 'Large irregular pale green to purplish-black water-soaked patches on leaves; white velvety spore growth may appear on undersides during damp mornings.',
 'Caused by Phytophthora infestans carried on wind and moisture from infected solanaceous hosts.',
 'Remove and bag heavily infected plants promptly without shaking spores onto healthy foliage; stop overhead watering; seek local extension advice immediately for approved control measures.',
 'Ensure generous plant spacing and greenhouse ventilation; water only at soil level early in the day; select late-blight-tolerant tomato varieties.',
 'Contact an agricultural extension officer immediately when Late Blight is suspected, especially during cool rainy periods.',
 'assets/images/crops/tomato.png'),

('tomato-leaf-mold', 'Tomato with Leaf Mold', 'Leaf Mold', 'Tomato', 0, 'MODERATE',
 'Yellow patches on upper tomato leaves paired with olive-green mold underneath.',
 'Tomato Leaf Mold thrives in high-humidity greenhouses, polyhouses, and densely planted gardens.',
 'Pale green or yellowish blotches on upper leaf surfaces corresponding to velvety olive-green to grayish-purple mold patches on the underside.',
 'Caused by Passalora fulva (Fulvia fulva) proliferating whenever relative humidity exceeds 85% with poor ventilation.',
 'Increase greenhouse ventilation and reduce humidity immediately; prune lower leaves to improve airflow; consult a local advisor regarding approved treatments following label rules.',
 'Space plants adequately; heat or vent greenhouses before dusk to prevent condensation; sanitize greenhouse structures between crops.',
 'Consult a protected-cultivation specialist if mold spreads onto blossoms or upper canopy leaves.',
 'assets/images/crops/tomato.png'),

('tomato-septoria-leaf-spot', 'Tomato with Septoria Leaf Spot', 'Septoria Leaf Spot', 'Tomato', 0, 'MODERATE',
 'Numerous small circular spots with dark borders and pale gray centers on lower leaves.',
 'Septoria Leaf Spot rapidly defoliates tomato plants from the bottom up during warm, wet weather if left unchecked.',
 'Many small (2-3 mm) circular spots with dark brown margins and tan or light-gray centers containing tiny black specks; leaves turn yellow and drop.',
 'Caused by Septoria lycopersici overwintering on infected tomato debris and nightshade weeds and splashing onto foliage during rain or watering.',
 'Carefully remove spotted lower leaves during dry weather; apply clean straw or plastic mulch; consult an extension office about regionally approved foliar protectants per label directions.',
 'Control horsenettle and nightshade weeds; avoid overhead watering; sanitize cages and stakes after the season and rotate crops.',
 'Consult an agronomist if defoliation advances above the mid-canopy during fruiting.',
 'assets/images/crops/tomato.png'),

('tomato-spider-mites', 'Tomato with Spider Mites or Two-spotted Spider Mite', 'Two-Spotted Spider Mite Damage', 'Tomato', 0, 'MODERATE',
 'Fine yellow stippling and bronzing caused by tiny sap-feeding mites on leaf undersides.',
 'Two-spotted spider mites proliferate rapidly in hot, dry, dusty conditions and weaken tomato plants by piercing leaf cells.',
 'Fine pale yellow stippling across upper leaf surfaces, progressing to bronzed leaves and delicate webbing on undersides and shoot tips.',
 'Caused by Tetranychus urticae mites reproducing rapidly in warm, dry environments, often aggravated by dust or broad-spectrum sprays.',
 'Rinse leaf undersides gently with clean water where practical; conserve natural predatory mites; consult a local extension advisor for locally approved miticide or insecticidal soap guidance.',
 'Avoid water stress; reduce dust near field rows; inspect leaf undersides weekly during hot dry spells.',
 'Consult an extension entomologist if webbing covers growing tips across multiple rows.',
 'assets/images/crops/tomato.png'),

('tomato-target-spot', 'Tomato with Target Spot', 'Target Spot', 'Tomato', 0, 'MODERATE',
 'Zonate brown lesions with light centers that can affect tomato leaves and fruit.',
 'Target Spot is a fungal disease common in warm, humid tomato production regions affecting foliage and occasionally stems and fruit.',
 'Small brown water-soaked spots enlarging into round lesions with subtle concentric zoning and yellowing margins.',
 'Caused by Corynespora cassiicola surviving on crop debris and alternate hosts in warm, humid weather.',
 'Remove severely infected lower leaves; optimize airflow and drip irrigation; consult a local agronomist for approved fungal management recommendations.',
 'Practice crop rotation, stake plants properly, and sanitize plant debris promptly after harvest.',
 'Consult a specialist if lesions also appear as sunken pits on green tomatoes.',
 'assets/images/crops/tomato.png'),

('tomato-yellow-leaf-curl-virus', 'Tomato Yellow Leaf Curl Virus', 'Yellow Leaf Curl Virus (TYLCV)', 'Tomato', 0, 'HIGH',
 'Upward cupping, yellowing margins, and severe stunting of young tomato leaves.',
 'Tomato Yellow Leaf Curl Virus is a viral disease transmitted by silverleaf whiteflies that severely reduces flowering and fruit set.',
 'Upward curling and cupping of young leaves, interveinal and marginal yellowing, thickened leathery foliage, and stunted bush-like growth.',
 'Caused by Begomovirus (TYLCV) transmitted primarily by the whitefly vector Bemisia tabaci.',
 'No chemical cure exists for infected plants; rogue out severely symptomatic young plants carefully to reduce virus reservoirs and consult local extension experts on whitefly vector management.',
 'Use yellow sticky traps and fine insect-proof netting in nurseries; plant TYLCV-resistant varieties; control weed hosts around fields.',
 'Consult an agricultural virologist or extension officer early to confirm viral infection versus nutrient or herbicide stress.',
 'assets/images/crops/tomato.png'),

('tomato-mosaic-virus', 'Tomato Mosaic Virus', 'Tomato Mosaic Virus (ToMV)', 'Tomato', 0, 'HIGH',
 'Light and dark green mottled mosaic patterns and distorted fern-like leaflets.',
 'Tomato Mosaic Virus is a highly persistent mechanical-contact virus spread by hands, tools, and contaminated plant sap.',
 'Alternating light-green and dark-green mosaic mottling, leaf puckering, narrowed strap-like leaflets, and stunted growth.',
 'Caused by Tobamovirus transmitted mechanically through pruning, handling, contaminated tools, or infected seed.',
 'Isolate affected plants; wash hands thoroughly with soap and sanitize tools in approved disinfectant solutions before touching healthy plants; avoid tobacco use near tomatoes.',
 'Purchase certified virus-tested seed and resistant cultivars; sanitize benches, stakes, and trays between crop cycles.',
 'Consult a plant diagnostic clinic if mosaic symptoms appear across greenhouse blocks.',
 'assets/images/crops/tomato.png'),

('tomato-healthy', 'Healthy Tomato Plant', 'Healthy Leaf', 'Tomato', 1, 'HEALTHY',
 'Deep green compound tomato foliage showing balanced growth and zero lesions.',
 'The tomato leaf displays normal color, healthy venation, and no visible signs of fungal, bacterial, or viral disease.',
 'Rich uniform green leaflets, crisp margins, no target rings, yellowing halos, or underside mold.',
 'Balanced watering, good airflow, clean soil mulch, and consistent field monitoring.',
 'No treatment required. Continue routine scouting of lower and upper leaves.',
 'Maintain drip irrigation, mulching, pruning for airflow, and crop rotation.',
 'Consult an agronomist if blossom drop or fruit cracking occurs later in the season.',
 'assets/images/crops/tomato.png'),

-- ADDITIONAL PLANTVILLAGE CROPS (15 classes so all 38 ONNX labels map cleanly)
('blueberry-healthy', 'Healthy Blueberry Plant', 'Healthy Leaf', 'Blueberry', 1, 'HEALTHY',
 'Healthy blueberry foliage with clean glossy leaves and no fungal spotting.',
 'The blueberry leaf appears healthy without scorch, rust, or powdery mildew symptoms.',
 'Uniform green oval leaf blade with intact margins and normal texture.',
 'Well-drained acidic soil, proper mulching, and balanced irrigation.',
 'No treatment needed. Continue periodic field observation.',
 'Maintain acidic soil pH (4.5-5.5), drip irrigation, and winter pruning.',
 'Consult a berry specialist if interveinal chlorosis indicates iron deficiency.',
 'assets/images/crops/blueberry.png'),

('cherry-powdery-mildew', 'Cherry with Powdery Mildew', 'Powdery Mildew', 'Cherry', 0, 'MODERATE',
 'White powdery fungal coating on young cherry leaves and shoot tips.',
 'Cherry Powdery Mildew reduces shoot vigor and leaf photosynthesis during warm, dry days followed by humid nights.',
 'White dusty or felt-like fungal patches on leaves, slight upward leaf curling, and stunted shoot tips.',
 'Caused by Podosphaera clandestina overwintering in buds and fallen leaves.',
 'Prune out heavily infected water sprouts; improve canopy airflow; consult a local horticulture advisor for regionally approved mildew management per label rules.',
 'Avoid excessive nitrogen fertilization that promotes lush susceptible shoots; prune trees for sunlight penetration.',
 'Consult a fruit specialist if powdery growth spreads onto ripening cherries.',
 'assets/images/crops/cherry.png'),

('cherry-healthy', 'Healthy Cherry Plant', 'Healthy Leaf', 'Cherry', 1, 'HEALTHY',
 'Clean serrated cherry foliage without powdery mildew or leaf spot.',
 'The cherry leaf shows healthy green coloration and intact margins.',
 'Uniform dark green blade without white powdery patches or necrotic holes.',
 'Balanced orchard nutrition and good air circulation.',
 'No treatment required. Continue normal seasonal monitoring.',
 'Maintain annual pruning and orchard floor hygiene.',
 'Consult an advisor if gummosis or bark cracking is observed.',
 'assets/images/crops/cherry.png'),

('orange-citrus-greening', 'Orange with Citrus Greening', 'Citrus Greening (Huanglongbing)', 'Orange', 0, 'HIGH',
 'Asymmetrical blotchy yellow mottling across citrus leaves.',
 'Citrus Greening (Huanglongbing / HLB) is a serious bacterial vascular disease spread by Asian citrus psyllids.',
 'Blotchy, asymmetrical yellow mottling crossing leaf veins (unlike symmetrical zinc deficiency), twig dieback, and small lopsided bitter fruit.',
 'Caused by Candidatus Liberibacter asiaticus vectored by the Asian citrus psyllid.',
 'Do not move propagation material from symptomatic trees; contact local agricultural quarantine or extension authorities immediately for confirmation and approved psyllid management.',
 'Use certified disease-free nursery trees from enclosed screenhouses and monitor regularly for citrus psyllids.',
 'Mandatory consultation with local department of agriculture / citrus extension specialists is strongly advised when HLB is suspected.',
 'assets/images/crops/orange.png'),

('peach-bacterial-spot', 'Peach with Bacterial Spot', 'Bacterial Spot', 'Peach', 0, 'HIGH',
 'Angular dark purple-brown spots on peach leaves that drop out leaving shot-holes.',
 'Peach Bacterial Spot weakens foliage and causes pitting on fruit, particularly in sandy soils and windy wet seasons.',
 'Small angular water-soaked lesions along midribs and tips that turn purple-brown and drop out, giving leaves a tattered shot-hole appearance.',
 'Caused by Xanthomonas arboricola pv. pruni overwintering in twigs and spreading via wind-driven rain.',
 'Maintain tree vigor and balanced nutrition; consult an orchard extension agent regarding approved protective schedules following product labels.',
 'Plant resistant peach varieties and establish windbreaks in exposed orchards.',
 'Consult a stone-fruit specialist if twigs develop dark spring cankers.',
 'assets/images/crops/peach.png'),

('peach-healthy', 'Healthy Peach Plant', 'Healthy Leaf', 'Peach', 1, 'HEALTHY',
 'Healthy elongated peach leaf without shot-hole lesions or leaf curl.',
 'The peach foliage appears clean, green, and vigorous.',
 'Smooth lanceolate green leaf without angular spots or puckering.',
 'Proper dormant sanitation, pruning, and balanced orchard care.',
 'No treatment required.',
 'Keep orchard floor clean and monitor new growth in spring.',
 'Consult an extension officer if leaf blistering occurs in early spring.',
 'assets/images/crops/peach.png'),

('raspberry-healthy', 'Healthy Raspberry Plant', 'Healthy Leaf', 'Raspberry', 1, 'HEALTHY',
 'Healthy compound raspberry leaf with crisp serrated leaflets.',
 'The raspberry foliage shows normal green color and no visible rust or cane blight symptoms.',
 'Uniform green leaflets without yellow mottling or orange pustules.',
 'Good cane thinning, trellis airflow, and clean soil drainage.',
 'No treatment required.',
 'Prune out spent floricanes after harvest and keep rows weed-free.',
 'Consult a berry agronomist if primocanes wilt unexpectedly.',
 'assets/images/crops/raspberry.png'),

('soybean-healthy', 'Healthy Soybean Plant', 'Healthy Leaf', 'Soybean', 1, 'HEALTHY',
 'Vigorous trifoliate soybean leaf free from rust, frog-eye spot, or chlorosis.',
 'The soybean foliage looks healthy with smooth green leaflets.',
 'Uniform green blade without brown spots or yellowing halos.',
 'Balanced soil inoculation, crop rotation, and weed control.',
 'No treatment required.',
 'Rotate soybeans with cereal crops and scout lower leaves mid-season.',
 'Consult an agronomist if sudden death syndrome or pod discoloration appears.',
 'assets/images/crops/soybean.png'),

('squash-powdery-mildew', 'Squash with Powdery Mildew', 'Powdery Mildew', 'Squash', 0, 'MODERATE',
 'White talcum-like powdery spots spreading across upper and lower squash leaves.',
 'Squash Powdery Mildew weakens cucurbit vines, causing premature leaf senescence and sunburned fruit.',
 'Circular white powdery patches on leaves and petioles that merge to coat the surface, later yellowing and drying out leaves.',
 'Caused by Podosphaera xanthii wind-borne conidia favored by dense foliage and warm dry-to-humid cycles.',
 'Remove heavily coated older leaves carefully; improve vine spacing; consult a local extension advisor for regionally approved cucurbit mildew sprays following label instructions.',
 'Plant powdery-mildew-tolerant squash hybrids, provide full sun and wide row spacing, and water at soil level.',
 'Consult an advisor if young vines lose foliage rapidly before fruit maturity.',
 'assets/images/crops/squash.png'),

('strawberry-leaf-scorch', 'Strawberry with Leaf Scorch', 'Leaf Scorch', 'Strawberry', 0, 'MODERATE',
 'Irregular dark purple blotches giving strawberry leaves a scorched appearance.',
 'Strawberry Leaf Scorch reduces plant vigor and runner production in warm, wet beds.',
 'Numerous small irregular dark purple-to-reddish spots without white centers; spots coalesce until leaf margins curl and look scorched.',
 'Caused by Diplocarpon earlianum overwintering on infected leaves and spreading via splashing water.',
 'Remove severely scorched older leaves after harvest; switch to drip irrigation; consult a horticulture officer for locally approved bed management options.',
 'Renovate beds properly after harvest, use resistant cultivars, and space plants for fast drying.',
 'Consult a specialist if crown rot or root browning accompanies leaf scorching.',
 'assets/images/crops/strawberry.png'),

('strawberry-healthy', 'Healthy Strawberry Plant', 'Healthy Leaf', 'Strawberry', 1, 'HEALTHY',
 'Bright green trifoliate strawberry foliage free from scorch or leaf spots.',
 'The strawberry leaf exhibits healthy green color and clean toothed margins.',
 'Even green leaflets with no purple blotches or scorched borders.',
 'Clean mulch, drip irrigation, and healthy planting crowns.',
 'No treatment required.',
 'Maintain straw mulch beneath berries and renovate beds annually.',
 'Consult an advisor if runners stunt or leaves bronze during hot weather.',
 'assets/images/crops/strawberry.png');
