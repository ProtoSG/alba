-- Thesis data model (section 8): 10 tables, UUID keys, sensitive columns stored encrypted (TEXT, AES-256-GCM by the app).
-- The dev database holds no real data, so the MVP tables are dropped.
DROP TABLE IF EXISTS assessments;
DROP TABLE IF EXISTS users;

CREATE TABLE usuario (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE consentimiento (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id  UUID NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    version     VARCHAR(20) NOT NULL,
    accepted_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at  TIMESTAMPTZ,
    CHECK (revoked_at IS NULL OR revoked_at >= accepted_at)
);
CREATE INDEX idx_consentimiento_usuario ON consentimiento(usuario_id, accepted_at DESC);

-- 12 predictor variables, every column encrypted (the app writes base64 ciphertext).
CREATE TABLE perfil_estudiante (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id           UUID NOT NULL UNIQUE REFERENCES usuario(id) ON DELETE CASCADE,
    sex                  TEXT NOT NULL,
    age                  TEXT NOT NULL,
    semester             TEXT NOT NULL,
    health_sciences      TEXT NOT NULL,
    lives_with           TEXT NOT NULL,
    works                TEXT NOT NULL,
    income_reduction     TEXT NOT NULL,
    perceived_ses        TEXT NOT NULL,
    pss4_score           TEXT NOT NULL,
    sleep_hours          TEXT NOT NULL,
    sleep_quality        TEXT NOT NULL,
    social_support_score TEXT NOT NULL,
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE evaluacion (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id     UUID NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    total_score    INT NOT NULL CHECK (total_score BETWEEN 0 AND 27),
    severity_level VARCHAR(30) NOT NULL
        CHECK (severity_level IN ('MINIMAL', 'MILD', 'MODERATE', 'MODERATELY_SEVERE', 'SEVERE')),
    high_risk      BOOLEAN NOT NULL,
    item9_positive BOOLEAN NOT NULL,
    risk_band      VARCHAR(10) NOT NULL CHECK (risk_band IN ('LOW', 'MODERATE', 'HIGH')),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_evaluacion_usuario ON evaluacion(usuario_id, created_at DESC);

CREATE TABLE respuesta_item (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    evaluacion_id UUID NOT NULL REFERENCES evaluacion(id) ON DELETE CASCADE,
    item_number   INT NOT NULL CHECK (item_number BETWEEN 1 AND 9),
    value         TEXT NOT NULL, -- encrypted 0-3 answer
    UNIQUE (evaluacion_id, item_number)
);

CREATE TABLE modelo_version (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    version      VARCHAR(100) NOT NULL UNIQUE,
    algorithm    VARCHAR(100) NOT NULL,
    threshold    DOUBLE PRECISION NOT NULL CHECK (threshold BETWEEN 0 AND 1),
    metrics_json TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE prediccion (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    evaluacion_id    UUID NOT NULL UNIQUE REFERENCES evaluacion(id) ON DELETE CASCADE,
    modelo_version_id UUID REFERENCES modelo_version(id),
    status           VARCHAR(12) NOT NULL CHECK (status IN ('AVAILABLE', 'UNAVAILABLE', 'DISABLED')),
    probability      DOUBLE PRECISION CHECK (probability BETWEEN 0 AND 1),
    positive         BOOLEAN,
    threshold        DOUBLE PRECISION CHECK (threshold BETWEEN 0 AND 1),
    latency_ms       INT CHECK (latency_ms >= 0),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (status <> 'AVAILABLE' OR (probability IS NOT NULL AND positive IS NOT NULL AND modelo_version_id IS NOT NULL))
);
CREATE INDEX idx_prediccion_modelo ON prediccion(modelo_version_id);

CREATE TABLE recordatorio (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id    UUID NOT NULL UNIQUE REFERENCES usuario(id) ON DELETE CASCADE,
    enabled       BOOLEAN NOT NULL DEFAULT TRUE,
    interval_days INT NOT NULL DEFAULT 14 CHECK (interval_days BETWEEN 1 AND 90),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE contacto_bienestar (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id          UUID NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
    evaluacion_id       UUID REFERENCES evaluacion(id) ON DELETE SET NULL,
    channel             VARCHAR(10) NOT NULL CHECK (channel IN ('EMAIL', 'PHONE')),
    contact_value       TEXT NOT NULL, -- encrypted
    message             TEXT,          -- encrypted
    share_latest_result BOOLEAN NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE' CHECK (status IN ('PENDIENTE', 'ATENDIDO')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_contacto_usuario ON contacto_bienestar(usuario_id, created_at DESC);

CREATE TABLE contenido_psicoeducativo (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title       VARCHAR(200) NOT NULL,
    summary     VARCHAR(400) NOT NULL,
    body        TEXT NOT NULL,
    technique   VARCHAR(100) NOT NULL,
    risk_levels VARCHAR(40) NOT NULL CHECK (risk_levels ~ '^(low|moderate|high)(,(low|moderate|high))*$'),
    disclaimer  VARCHAR(300) NOT NULL
);

INSERT INTO contenido_psicoeducativo (title, summary, body, technique, risk_levels, disclaimer) VALUES
('Activación conductual: pequeñas actividades que suman',
 'Programar actividades agradables o con sentido ayuda a mejorar el estado de ánimo.',
 E'Cuando el ánimo baja, solemos hacer menos cosas, y eso puede mantener el decaimiento. La activación conductual propone empezar por la acción, aunque la motivación todavía no llegue.\n\n1. Haga una lista de actividades que le gustaban o le daban sensación de logro (caminar, llamar a un amigo, cocinar, escuchar música).\n2. Elija una muy pequeña para hoy y fije la hora.\n3. Al terminar, anote cómo se sintió del 0 al 10.\n4. Aumente de a poco la cantidad y la dificultad de las actividades.\n\nObservar qué actividades mejoran su ánimo le permite repetirlas con más frecuencia.',
 'Activación conductual', 'low,moderate',
 'Este contenido no reemplaza la atención de un profesional de salud mental.'),
('Registro de pensamientos: mirar la situación con más equilibrio',
 'Identificar el pensamiento automático y buscar una alternativa más ajustada a la evidencia.',
 E'La reestructuración cognitiva parte de que la forma de interpretar una situación influye en lo que sentimos.\n\n1. Describa la situación en una frase.\n2. Anote el pensamiento automático que apareció y la emoción asociada, con su intensidad de 0 a 100.\n3. Busque evidencia a favor y en contra de ese pensamiento.\n4. Escriba un pensamiento alternativo más equilibrado y vuelva a calificar la emoción.\n\nPractique con una situación a la vez; con la repetición se vuelve más sencillo.',
 'Reestructuración cognitiva', 'moderate,high',
 'Este contenido no reemplaza la atención de un profesional de salud mental.'),
('Higiene del sueño: rutinas para descansar mejor',
 'Hábitos simples que favorecen un sueño reparador, un factor clave del bienestar.',
 E'Dormir poco o mal afecta el ánimo y la concentración. Estas pautas, usadas en la terapia cognitivo conductual del insomnio, pueden ayudar.\n\n1. Acuéstese y levántese a horas similares todos los días.\n2. Evite pantallas, cafeína y comidas pesadas en las horas previas a dormir.\n3. Use la cama solo para dormir; si no concilia el sueño en unos 20 minutos, levántese y haga algo tranquilo.\n4. Procure luz natural en la mañana y actividad física durante el día.\n\nSi los problemas de sueño persisten, consulte con un profesional de salud.',
 'Higiene del sueño', 'low,moderate,high',
 'Este contenido no reemplaza la atención de un profesional de salud mental.'),
('Respiración lenta y relajación muscular',
 'Ejercicios breves para disminuir la tensión física asociada al estrés y la ansiedad.',
 E'La respiración lenta activa la respuesta de relajación del cuerpo.\n\n1. Siéntese cómodamente y apoye una mano sobre el abdomen.\n2. Inspire por la nariz contando hasta 4, sintiendo cómo se eleva el abdomen.\n3. Exhale por la boca contando hasta 6.\n4. Repita durante 5 minutos.\n\nPuede complementarlo tensando y soltando por turnos grupos de músculos (manos, brazos, hombros, piernas) durante unos segundos cada uno. Practíquelo a diario, no solo en momentos difíciles.',
 'Relajación y respiración diafragmática', 'low,moderate,high',
 'Este contenido no reemplaza la atención de un profesional de salud mental.'),
('Organice sus tareas: resolución de problemas paso a paso',
 'Dividir una carga académica abrumadora en pasos concretos y manejables.',
 E'La sensación de estar desbordado suele mejorar al convertir el problema en pasos concretos.\n\n1. Defina el problema con precisión (por ejemplo, "tengo tres entregas esta semana").\n2. Anote todas las opciones que se le ocurran, sin juzgarlas.\n3. Elija la más viable y divídala en tareas pequeñas con fecha.\n4. Estudie en bloques de 25 a 45 minutos con pausas cortas.\n5. Revise al final de la semana qué funcionó y qué ajustar.',
 'Resolución de problemas', 'low,moderate',
 'Este contenido no reemplaza la atención de un profesional de salud mental.'),
('Apóyese en su red y conozca cuándo pedir ayuda profesional',
 'Hablar con personas de confianza y acudir a un profesional son pasos de cuidado personal.',
 E'Compartir lo que siente con alguien de confianza puede aliviar la carga. Buscar ayuda es una señal de cuidado, no de debilidad.\n\n1. Identifique a dos o tres personas con quienes pueda conversar.\n2. Dígales concretamente qué necesita (ser escuchado, compañía, ayuda con una tarea).\n3. Si los malestares duran más de dos semanas o afectan sus estudios, su sueño o su vida diaria, consulte con un profesional de salud mental o con el servicio de bienestar universitario.\n4. Si tiene pensamientos de hacerse daño, comuníquese de inmediato con la Línea 113, opción 5 (24 horas), o con el SAMU al 106 en una emergencia.',
 'Plan de apoyo social', 'moderate,high',
 'Este contenido no reemplaza la atención de un profesional de salud mental.'),
('Autorregistro del estado de ánimo',
 'Anotar cada día cómo se siente ayuda a reconocer patrones y a evaluar sus avances.',
 E'El autorregistro es una herramienta básica de la terapia cognitivo conductual.\n\n1. Cada noche califique su ánimo del 0 al 10.\n2. Anote las actividades principales del día y el momento en que se sintió mejor o peor.\n3. Al cabo de una semana, revise qué situaciones, hábitos o personas se relacionan con los mejores días.\n4. Use esa información para planificar más actividades que le hacen bien.\n\nPuede complementar este registro con la evaluación periódica de la aplicación.',
 'Autorregistro', 'low,moderate',
 'Este contenido no reemplaza la atención de un profesional de salud mental.'),
('Cuando el malestar es intenso: cuidarse y pedir ayuda',
 'Pasos de autocuidado inmediato y recursos de ayuda ante un malestar intenso.',
 E'Si su resultado indica un malestar importante, no está solo y existen opciones de apoyo.\n\n1. Hable hoy con alguien de confianza y cuéntele cómo se siente.\n2. Procure comer, dormir y moverse con la mayor regularidad posible, sin exigirse de más.\n3. Evite el alcohol y otras sustancias, que pueden empeorar el ánimo.\n4. Solicite una evaluación con un profesional de salud mental; puede iniciar el contacto con Bienestar Universitario desde la aplicación.\n5. Ante pensamientos de hacerse daño, llame a la Línea 113, opción 5 (24 horas), o al SAMU 106 en una emergencia.',
 'Autocuidado y plan de seguridad', 'high',
 'Este contenido no reemplaza la atención de un profesional de salud mental.');
