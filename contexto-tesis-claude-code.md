# Contexto de la tesis para Claude Code

> **Para Claude Code:** este archivo resume lo que el informe de tesis dice sobre el sistema (requisitos, reglas, arquitectura, modelo de ML y estado). El código del repositorio es la fuente de verdad de **lo que está implementado**; este archivo es la fuente de verdad de **lo que la tesis promete**.
>
> **Tu tarea:**
> 1. Compara el código con este documento, sección por sección.
> 2. Completa la sección 15, "Reporte de vuelta", con lo que encuentres.
> 3. No cambies en el código un valor fijado aquí (umbrales, tiempos, reglas) sin avisar: si el código y la tesis difieren, hay que decidir cuál se corrige.
> 4. Implementa los pendientes de la sección 13 respetando las reglas de este documento.

---

## 1. Proyecto

| Campo | Valor |
|---|---|
| Título | Aplicativo móvil para la detección temprana y seguimiento de síntomas depresivos en estudiantes universitarios de Lima Metropolitana aplicando algoritmo de Machine Learning |
| Universidad | UNMSM – Facultad de Ingeniería de Sistemas e Informática (FISI) |
| Tesistas | Diego Salazar García, Giovanni Arias Chumpitaz |
| Docente | Lenis Rossi Wong Portillo |
| Informe | Google Docs `1UZ1UK-FHUYCFMaJsZGlJ5PfgTi2wUOk2tubbOx_RyKw` |
| Repositorio revisado antes | `ProtoSG/alba` (GitHub) |
| Población | Estudiantes de pregrado de la UNMSM, 18 años o más, matriculados en 2026 |

### Objetivos específicos

- **OE1:** analizar en el Estado del Arte los factores, instrumentos, prevalencia e intervenciones sobre depresión en universitarios peruanos, para definir las variables predictoras y el instrumento de tamizaje. **Ya está cumplido en el capítulo 3.**
- **OE2:** diseñar y evaluar el modelo de ML que estima el riesgo (PHQ-9 ≥ 10). Compara regresión logística, Random Forest y XGBoost con datos de estudiantes de la UNMSM.
- **OE3:** desarrollar el aplicativo móvil: tamizaje PHQ-9, modelo predictivo, alerta ante riesgo alto y seguimiento.
- **OE4:** validar el aplicativo con un piloto. Mide el desempeño del modelo (sensibilidad y AUC-ROC) y la usabilidad con el cuestionario SUS.

---

## 2. Estado del informe

| Capítulo | Estado |
|---|---|
| 1. Introducción | Escrito |
| 2. Marco teórico | Escrito; incluye la 2.11.2, WCAG 2.2 nivel AA |
| 3. Estado del arte (revisión sistemática) | Escrito |
| 4. Metodología | Solo títulos; el texto está guardado y se repone cuando se pida |
| 5. Desarrollo de la propuesta | Escrito: 5.1 CRISP-DM y 5.2 construcción del sistema. **Describe el sistema según los hitos; hay que verificarlo contra el código** |
| 6. Resultados y discusión | Solo títulos; necesita las métricas del modelo y el SUS |
| 7. Conclusiones y trabajos futuros | Solo títulos |

**Figuras del capítulo 5 que dependen del código:**

| Figura | Contenido | Origen |
|---|---|---|
| 7 | Capturas de P01 a P03 | Capturas de la app |
| 8 | Capturas de P05 a P07, en el escenario con ítem 9 positivo | Capturas de la app |
| 9 | Capturas de P09 y P10 | Capturas de la app |
| 10 | Diagrama de secuencia del envío de una evaluación (app → backend → ML) | Diagrama a partir del código |

---

## 3. Arquitectura y stack

- **App móvil:** React Native (Expo) con TypeScript estricto, para Android e iOS desde una sola base de código.
- **Backend:** Spring Boot con Java 21, JWT sin estado y BCrypt. Es un monolito modular con 9 módulos: autenticación, consentimiento, perfil, evaluación, predicción, seguimiento, recordatorio, bienestar y contenido.
- **Base de datos:** PostgreSQL 16, con migraciones Flyway e identificadores UUID.
- **Microservicio de ML:** Python 3.12 con FastAPI. Carga `modelo.joblib` y `metadata.json`.
- **Despliegue:** Docker Compose, todo con un solo comando (RNF09), con los perfiles `piloto` y `observabilidad`.

### Servicios de Docker Compose (Tabla 21 del informe)

| Servicio | Imagen | Puerto | Perfil | Función |
|---|---|---|---|---|
| db | postgres:16-alpine | 5432, solo interno | — | Base de datos |
| backend | Java 21 (`./backend`) | 8080, solo local | — | API REST; funciona aunque el ML no responda |
| ml | Python 3.12 (`./ml`) | 8000, solo interno | — | Estimación; lee el modelo de un volumen de solo lectura |
| proxy | caddy:2-alpine | 80 y 443 | piloto | HTTPS con certificado automático |
| prometheus | prom/prometheus:v2.55.1 | 9090, solo interno | observabilidad | Recolecta métricas cada 15 s |
| grafana | grafana/grafana:11.3.0 | 3000, solo local | observabilidad | Paneles |

- Todos los servicios están en una red interna. Solo el proxy publica puertos hacia internet.
- Los datos de PostgreSQL van en un volumen persistente. Cada servicio tiene healthcheck y reinicio automático.
- Los secretos (credenciales de la BD, secreto JWT y clave de cifrado) van en un archivo `.env` que no se versiona, y se regeneran para el piloto.
- Antes de cada actualización se respalda la BD, y cada versión se etiqueta en Git.
- **Entornos:**
  - Desarrollo: local y solo con datos de prueba.
  - Piloto: servidor virtual de 2 vCPU, 4 GB de RAM y 30 GB de disco como mínimo.

### Decisiones de arquitectura (Tabla 18)

| Código | Decisión |
|---|---|
| A1 | El riesgo alto se calcula con reglas fijas en el backend, nunca con el modelo (RNF07) |
| A2 | El resultado del PHQ-9 se entrega aunque el microservicio falle |
| A3 | El microservicio recibe solo las 12 variables no clínicas: nunca ítems del PHQ-9 ni identidad |
| A4 | El ML va en un microservicio separado; el modelo se reemplaza sin tocar el backend (RNF08) |
| A5 | JWT sin estado; el token vence a los 60 minutos |
| A6 | Un solo backend modular |
| A7 | La BD no se expone fuera de la red interna (RNF01) |

---

## 4. Requisitos funcionales (Tabla 15)

El estado se tomó de los hitos (Tabla 22), así que **hay que verificarlo**.

| ID | Requisito | Prioridad | CU | Estado según el informe |
|---|---|---|---|---|
| RF01 | Autenticar al estudiante mediante JWT | Debe | CU01 | Implementado |
| RF02 | Registrar el consentimiento informado (fecha y versión) y permitir revocarlo | Debe | CU01 | **Parcial: falta el versionado y la revocación desde la app** |
| RF03 | Presentar el PHQ-9 completo, sin permitir enviarlo incompleto | Debe | CU02 | Implementado y verificado |
| RF04 | Calcular el puntaje (0 a 27) y el nivel de severidad | Debe | CU02, CU04 | Implementado |
| RF05 | Estimar el riesgo con el modelo de ML, separado del puntaje | Debe | CU03 | Integración hecha; se activa cuando el modelo cumpla el RNF06 |
| RF06 | Mostrar recursos de ayuda ante puntaje ≥ 15 o ítem 9 > 0 | Debe | CU04 | Implementado |
| RF07 | Solicitar contacto voluntario con Bienestar | Debería | CU04 | **Pendiente** |
| RF08 | Enviar recordatorios de reevaluación desactivables | Debería | CU05 | **Pendiente** |
| RF09 | Mostrar el historial de evaluaciones | Debe | CU05 | Implementado |
| RF10 | Graficar la evolución del puntaje | Debe | CU05 | Implementado |
| RF11 | Ofrecer contenido psicoeducativo según el nivel de riesgo | Debería | CU06 | Implementado |
| RF12 | Exportar el informe de progreso en PDF | Podría | CU05 | **Pendiente** |
| RF13 | Registrar la versión y las métricas del modelo en uso | Debería | CU03 | Implementado (según los hitos) |
| RF14 | Ofrecer a Bienestar reportes agregados y anónimos | Podría (futuro) | — | Fuera del alcance del piloto |
| RF15 | Registrar el perfil con las variables predictoras, sin nombre ni DNI | Debe | CU02, CU03 | Implementado |

## 5. Requisitos no funcionales (Tabla 16)

| ID | Categoría | Requisito |
|---|---|---|
| RNF01 | Seguridad | TLS en tránsito, **cifrado en reposo** (columnas sensibles, con la clave en una variable de entorno; **pendiente**), JWT y contraseñas con hash |
| RNF02 | Compatibilidad | Android e iOS desde una sola base de código |
| RNF03 | Rendimiento | Predicción en menos de 2 s en el percentil 95 |
| RNF04 | Usabilidad | SUS promedio ≥ 68 con al menos 10 estudiantes |
| RNF05 | Normativa | Ley N.° 29733 y su reglamento (D.S. 016-2024-JUS): finalidad, minimización, consentimiento versionado y revocable, derechos ARCO |
| RNF06 | Modelo | Sensibilidad ≥ 0.70 y AUC-ROC ≥ 0.70 en validación cruzada |
| RNF07 | Ética clínica | Ninguna pantalla emite un diagnóstico; recursos de ayuda en el 100 % de los casos de riesgo alto |
| RNF08 | Mantenibilidad | Capas separadas: app, backend, ML y BD |
| RNF09 | Despliegue | Un solo comando de Docker Compose |
| RNF10 | Observabilidad | Métricas del backend y del ML en Prometheus y Grafana |

## 6. Reglas de negocio (Tabla 17)

> Los códigos RN01 a RN10 los puso el informe; en los hitos no tenían código. Si el código o la ERS usan otra numeración, repórtalo.

| Código | Regla | Valor |
|---|---|---|
| RN01 | Puntaje PHQ-9 | Suma de los 9 ítems, de 0 a 27 |
| RN02 | Severidad | Mínimo 0–4, leve 5–9, moderado 10–14, moderadamente severo 15–19, severo 20–27 |
| RN03 | Riesgo alto | Puntaje ≥ 15 **o** ítem 9 > 0, calculado en el servidor con reglas fijas |
| RN04 | Etiqueta del modelo | PHQ-9 ≥ 10, sin usar los ítems como predictores |
| RN05 | Consentimiento | Sin consentimiento vigente no se evalúa; el servidor responde `CONSENTIMIENTO_REQUERIDO` |
| RN06 | Recursos de ayuda | Línea 113 opción 5 y SAMU 106, **antes** de cualquier otro contenido |
| RN07 | Tiempo de espera del ML | 1.5 s; si se agota, la estimación queda como "no disponible" |
| RN08 | Sesión | 60 minutos |
| RN09 | Recordatorio | Cada 14 días por defecto, desactivable |
| RN10 | Reportes para Bienestar | Agregados y anónimos; no se muestran grupos de menos de 5 estudiantes |

---

## 7. Casos de uso y pantallas

| CU | Nombre | Pantallas |
|---|---|---|
| CU01 | Gestionar cuenta y consentimiento | P01 Acceso, P02 Consentimiento, P03 Perfil, P12 Ajustes |
| CU02 | Responder el PHQ-9 | P04 Inicio, P05 Cuestionario |
| CU03 | Generar la estimación con ML | P06 Resultado (recuadro de la estimación) |
| CU04 | Consultar el resultado y la alerta | P06 Resultado, P07 Recursos de ayuda, P08 Contacto con Bienestar |
| CU05 | Historial y evolución | P09 Seguimiento |
| CU06 | Contenido psicoeducativo | P10 Biblioteca, P11 Detalle |

- **Relaciones:** CU02 incluye a CU03, y el contacto con Bienestar extiende a CU04. El estudiante es el actor principal; el microservicio de ML es actor secundario, y Bienestar participa solo si el estudiante lo pide.
- **Navegación:** en el primer ingreso, el flujo es Acceso → Consentimiento → Perfil → Inicio. Luego hay una barra inferior con 4 pestañas: **Inicio, Seguimiento, Contenido y Ajustes**.

### Comportamiento que el informe describe (sección 5.2.5.1)

**Acceso:**
- Registro con correo y contraseña.
- El error de login **no** dice cuál de los dos datos falló.
- La sesión vence a los 60 minutos.

**Consentimiento:**
- Muestra la finalidad, los datos tratados, la voluntariedad y cómo revocarlo.
- La casilla es obligatoria, y "No acepto" cierra el flujo.

**Perfil:**
- Las 12 variables van en **dos pantallas**.
- Aclara que no se piden nombre ni DNI.

**PHQ-9:**
- Una pregunta por pantalla, 4 opciones de 0 a 3 y barra de progreso.
- Se puede volver atrás, y no se puede enviar con ítems vacíos.

**Resultado:**
- Muestra el puntaje de 0 a 27 y el nivel.
- La estimación del modelo va **en un recuadro aparte**.
- Lleva la leyenda "tamizaje, no diagnóstico".

**Riesgo alto:**
- La pantalla de recursos aparece **primero**, con Línea 113 opción 5 y SAMU 106.
- El ítem 9 positivo la activa aunque el puntaje sea bajo.

**Seguimiento:**
- Historial de la evaluación más reciente a la más antigua, con fecha, puntaje y nivel.
- Gráfico con líneas de referencia en **10, 15 y 20**.
- Con una sola evaluación, se muestra un mensaje que pide dos o más.

**Contenido:**
- Piezas basadas en TCC según el nivel de riesgo.
- Cada una aclara que no reemplaza la atención profesional.

**Accesibilidad (2.11.2):**
- El informe afirma que el diseño adopta **WCAG 2.2 AA**: contraste ≥ 4.5:1, texto ampliable al 200 % y controles de al menos 24×24.
- **Hay que verificarlo.**

---

## 8. Base de datos (Tabla 19): 10 tablas

| Área | Tablas |
|---|---|
| Cuenta y consentimiento | `usuario`, `consentimiento` (versionado) |
| Perfil | `perfil_estudiante` (12 variables, sin nombre ni DNI) |
| Tamizaje | `evaluacion`, `respuesta_item` |
| Predicción | `prediccion`, `modelo_version` |
| Seguimiento y apoyo | `recordatorio`, `contacto_bienestar` |
| Contenido | `contenido_psicoeducativo` |

- El dataset de entrenamiento, que viene del formulario anónimo, **no** se guarda en esta BD.

## 9. API REST

- **Tamaño:** el informe dice que hay **16 operaciones**. Todas exigen JWT, salvo el registro y el login.
- **Acceso:** cada consulta se filtra por el usuario del token.
- **Evaluación:** el POST de evaluación devuelve **en una sola respuesta** el puntaje, el nivel, el riesgo alto, la estimación del modelo y los recursos de ayuda.
- **Consentimiento:** sin consentimiento vigente, el servidor responde `CONSENTIMIENTO_REQUERIDO`.
- **Seguridad:** los logs no deben contener correos, respuestas ni datos del perfil.

### Flujo de envío de una evaluación (base para la Figura 10)

1. La app envía las 9 respuestas con el JWT.
2. El backend valida el token, el consentimiento vigente y que las respuestas estén completas.
3. El backend calcula el puntaje, el nivel y el riesgo alto (RN01 a RN03).
4. El backend guarda la evaluación y las respuestas **en una sola transacción**.
5. Si el perfil está completo, el backend envía las 12 variables al ML, con un tiempo de espera de 1.5 s.
6. El backend guarda la predicción con la versión del modelo. Si hubo error o se agotó el tiempo, la marca como "no disponible".
7. El backend responde con el resultado, la leyenda de tamizaje y, si corresponde, los recursos de ayuda.

---

## 10. Modelo de ML (sección 5.1, CRISP-DM)

### Problema
- Clasificación binaria: PHQ-9 ≥ 10. El corte viene de Kroenke et al. (2001), con sensibilidad y especificidad de 88 %.
- **Los ítems del PHQ-9, el puntaje y la severidad nunca son predictores.** Debe haber una prueba automática que lo verifique.
- El modelo **nunca** decide la alerta.

### Variables predictoras (Tabla 10): 12 variables

| Variable | Registro | Tipo |
|---|---|---|
| Sexo | Femenino / masculino / prefiero no decirlo | Categórica (one-hot) |
| Edad | Años, 18 o más | Numérica |
| Ciclo | 1 a 10 | Ordinal |
| Área de la carrera | Ciencias de la salud u otras | Binaria |
| Con quién vive | Solo / familia / otros | Categórica (one-hot) |
| Trabaja | Sí / no | Binaria |
| Reducción de ingresos familiares | Sí / no, en los últimos 6 meses | Binaria |
| Nivel socioeconómico percibido | 1 a 5 | Ordinal |
| Estrés percibido | PSS-4, de 0 a 16, con los ítems 2 y 3 invertidos | Numérica |
| Horas de sueño | Horas por noche | Numérica |
| Calidad del sueño | 1 a 4 | Ordinal |
| Apoyo social | 3 ítems de la MSPSS, de 3 a 21 | Numérica |

### Datos
- **Formulario:** Google Forms anónimo, generado con Apps Script. El orden es consentimiento → 12 variables → PHQ-9. Hay recursos de ayuda para todos, con un mensaje reforzado si el ítem 9 es mayor que 0.
- **Muestra:**
  - Meta: **470** respuestas válidas.
  - Mínimo: **300**; en ese caso, el modelo baja a 10 parámetros y se usa más regularización.
  - Base del cálculo: 10 eventos por parámetro, 14 parámetros y una prevalencia de alrededor del 30 %.
- **Ética:** la recolección empieza **después de la aprobación del comité de ética y de la autorización institucional**. Mientras tanto, el flujo se prueba con datos sintéticos, que no son evidencia del desempeño.

### Preparación
- Todo va en un `Pipeline` de scikit-learn (imputación, codificación y escalado), ajustado solo con el entrenamiento de cada partición.
- El escalado se aplica solo a la regresión logística.
- Si la prevalencia es menor al 25 %, se usan pesos de clase y estratificación (**no SMOTE**).

### Modelos e hiperparámetros (Tabla 11)

| Algoritmo | Espacio | Búsqueda |
|---|---|---|
| Regresión logística (L2) | C ∈ {0.01, 0.1, 1, 10}; class_weight ∈ {None, balanced} | Grid (8) |
| Random Forest | n_estimators ∈ {200, 500}; max_depth ∈ {3, 5, 8, None}; min_samples_leaf ∈ {1, 3, 5, 10}; max_features ∈ {sqrt, 0.5}; class_weight ∈ {None, balanced} | Random (30) |
| XGBoost | n_estimators ∈ {100, 300}; max_depth ∈ {2, 3, 4}; learning_rate ∈ {0.03, 0.1}; subsample y colsample_bytree ∈ {0.7, 1.0}; min_child_weight ∈ {1, 5}; reg_lambda ∈ {1, 10}; scale_pos_weight ∈ {1, razón entre clases} | Random (30) |

- **Referencias sin aprendizaje:** un clasificador que siempre predice positivo y otro aleatorio según la prevalencia.
- **Reproducibilidad:** Google Colab, con versiones fijadas en la primera celda y semilla fija.

### Validación y selección
- **Validación anidada:**
  - Ciclo externo: StratifiedKFold de 5 particiones × 3 repeticiones, es decir, 15 evaluaciones.
  - Ciclo interno: 3 particiones para los hiperparámetros y el umbral.
  - La métrica de selección es el AUC-ROC.
- **Umbral:** el de máxima especificidad entre los que tienen **sensibilidad ≥ 0.75**, elegido en el ciclo interno.
- **Métricas:**
  - Principales: sensibilidad y AUC-ROC.
  - Secundarias: especificidad, precisión, F1 y Brier.
  - Informativa: exactitud.
  - Se reporta la media ± DE con IC 95 % por bootstrap, más las matrices de confusión y las curvas ROC.
- **Reglas de selección**, fijadas antes de ver los resultados:
  1. Solo son elegibles los modelos con media de sensibilidad ≥ 0.70 y de AUC ≥ 0.70 (RNF06).
  2. Entre los elegibles, gana el de mayor AUC.
  3. Si uno más simple queda a menos de 0.02 de AUC, se prefiere el simple, en el orden LR, luego RF y luego XGB.
  4. Ante un empate, gana el de menor Brier.
  - Las comparaciones usan la prueba t corregida de Nadeau y Bengio.
  - **Si ninguno es elegible, la estimación se desactiva en la app** y el tamizaje sigue solo con el PHQ-9.
- **Interpretabilidad:**
  - LR: coeficientes estandarizados.
  - Árboles: importancia por permutación y SHAP.
  - Las variables más influyentes deberían ser el sueño, el estrés y el apoyo social. Si no lo son, se revisa si hay fuga de datos.

### Despliegue (5.1.6)
- El modelo final se reentrena con todos los datos y se exporta en dos archivos:
  - `modelo.joblib`: el Pipeline completo.
  - `metadata.json`: algoritmo, versión, fecha, **lista y orden de las variables (el contrato de entrada)**, umbral, métricas, número de casos y hash del modelo.
- **Operaciones del microservicio:**
  - `/predict`: recibe las 12 variables y devuelve la probabilidad, la clase y la versión.
  - `/health`, `/model-info` y `/metrics`.
- El microservicio valida que las 12 variables estén completas y dentro de su rango; si no, responde con error. Solo es accesible en la red interna.
- Para cambiar el modelo, se reemplazan los dos archivos y se reinicia el servicio.

---

## 11. Metodología de desarrollo (5.2.1)

- **Scrum adaptado a 2 personas.** El backlog tiene 14 historias en 5 épicas, más 5 tareas técnicas, priorizadas con MoSCoW.

| Épica | Historias | Requisitos |
|---|---|---|
| EP01 Acceso y consentimiento | HU01, HU02 | RF01, RF02 |
| EP02 Tamizaje PHQ-9 | HU03 a HU08 | RF03 a RF08, RF15 |
| EP03 Seguimiento | HU09 a HU11 | RF09, RF10, RF12 |
| EP04 Psicoeducación | HU12 | RF11 |
| EP05 Datos y privacidad | HU13, HU14 | RF14, RNF01 |
| Tareas técnicas | T01 a T05 | RF13, RNF03, RNF09 |

- **Prácticas:** contrato de la API primero, pruebas automáticas y Git con una rama por funcionalidad.
- **Definición de terminado:** la historia cumple sus criterios de aceptación, pasa las pruebas, cumple los RNF que le aplican y **ninguna pantalla presenta un resultado como diagnóstico**.

## 12. Pruebas que el informe declara (verificar que sigan siendo ciertas)

- **App móvil:** 17 pruebas unitarias, todas aprobadas, con TypeScript en modo estricto. Hay un recorrido E2E en 2 escenarios, uno con el ítem 9 positivo.
- **Backend:** 17 pruebas JUnit que cubren el cálculo del PHQ-9, JWT y el flujo completo de una evaluación.

---

## 13. Pendientes

### 13.1 Código (OE3)

| # | Pendiente | Criterios que exige la tesis |
|---|---|---|
| 1 | Consentimiento versionado y revocable desde la app (RF02, RNF05, RN05) | Guarda la fecha y la versión del texto. Se revoca desde P12 Ajustes. Tras revocar, el servidor rechaza evaluaciones con `CONSENTIMIENTO_REQUERIDO`. Si cambia la versión del texto, se pide aceptar de nuevo |
| 2 | Contacto voluntario con Bienestar (RF07, P08) | Lo inicia siempre el estudiante, desde el resultado o los recursos. Nunca se envían datos identificados sin su decisión expresa. Se guarda en `contacto_bienestar`. Los datos de contacto los valida Bienestar antes del piloto |
| 3 | Recordatorios de reevaluación (RF08, RN09) | Cada 14 días por defecto, configurables y desactivables desde Ajustes. Usan la tabla `recordatorio` y notificaciones de Expo |
| 4 | Informe de progreso en PDF (RF12) | Historial y gráfico de evolución, con la leyenda "tamizaje, no diagnóstico" |
| 5 | Cifrado en reposo (RNF01) | Columnas sensibles (respuestas, perfil y lo que corresponda) con la clave en una variable de entorno, fuera del repo |
| 6 | Verificar la accesibilidad AA | Contraste ≥ 4.5:1, texto escalable al 200 % sin cortes, objetivos táctiles ≥ 24×24 (recomendado 48 dp / 44 pt) |
| 7 | Prueba automática anti-fuga | Ninguna columna del PHQ-9 llega al modelo |
| 8 | Medir el RNF03 | p95 de la predicción < 2 s |

### 13.2 Modelo y datos (OE2)

1. Tener la aprobación ética y la autorización institucional, y luego recolectar los datos (meta 470, mínimo 300).
2. Explorar los datos: prevalencia, distribuciones, correlaciones, duplicados y respuestas inverosímiles.
3. Entrenar y evaluar según la sección 10, y exportar `modelo.joblib` y `metadata.json`.
4. Activar la estimación en la app solo si se cumple el RNF06.

### 13.3 Piloto (OE4)

1. Desplegar en el servidor con el perfil `piloto` (HTTPS con Caddy).
2. Hacer que al menos 10 estudiantes usen la app y respondan el SUS (meta ≥ 68).

### 13.4 Lo que el informe necesita del código

| Para | Qué |
|---|---|
| Figura 7 | Capturas de P01 Acceso, P02 Consentimiento y P03 Perfil |
| Figura 8 | Capturas de P05 PHQ-9, P06 Resultado y P07 Recursos, con el ítem 9 positivo |
| Figura 9 | Capturas de P09 Seguimiento (con 2 o más evaluaciones) y P10 Biblioteca |
| Figura 10 | Diagrama de secuencia del POST de evaluación, idealmente en Mermaid o PlantUML |
| Tabla 22 | Estado real de cada CU |
| 5.2.1 | Número actual de pruebas (app, JUnit, E2E) |
| 5.2.3 | Lista real de las operaciones de la API (¿siguen siendo 16?) |
| Capítulo 6 | Métricas del modelo (Tabla 12), resultado del SUS y p95 de la predicción |

---

## 14. Checklist: lo que el informe afirma y hay que confirmar en el código

**Autenticación y consentimiento**
- [ ] El JWT vence a los 60 min
- [ ] El error de login es genérico
- [ ] Las contraseñas usan BCrypt
- [ ] Todas las rutas exigen JWT, salvo el registro y el login
- [ ] Cada consulta se filtra por el usuario del token
- [ ] Sin consentimiento vigente se devuelve `CONSENTIMIENTO_REQUERIDO`
- [ ] "No acepto" cierra el flujo

**Reglas clínicas y evaluación**
- [ ] El puntaje, la severidad y el riesgo alto se calculan en el backend con RN01 a RN03
- [ ] La evaluación y las respuestas se guardan en una sola transacción
- [ ] La respuesta de evaluación trae todo en un solo payload
- [ ] Los logs no contienen correo, respuestas ni perfil

**Microservicio de ML**
- [ ] El tiempo de espera al ML es de 1.5 s, con el estado "no disponible"
- [ ] El ML recibe solo las 12 variables, valida su rango y no es accesible desde fuera
- [ ] Están `/predict`, `/health`, `/model-info` y `/metrics`
- [ ] La predicción guarda la versión del modelo (RF13)
- [ ] Existe un mecanismo para desactivar la estimación si no se cumple el RNF06

**Base de datos**
- [ ] UUID como identificadores y migraciones Flyway
- [ ] Están las 10 tablas con los nombres de la sección 8

**Despliegue**
- [ ] Servicios, imágenes, puertos, perfiles, healthchecks y volúmenes según la Tabla 21
- [ ] El modelo está en un volumen de solo lectura
- [ ] Prometheus recolecta cada 15 s
- [ ] Los secretos van en un `.env` no versionado

**Interfaz**
- [ ] El perfil va en 2 pantallas
- [ ] El PHQ-9 tiene una pregunta por pantalla, progreso y botón atrás
- [ ] El resultado lleva la leyenda de tamizaje y la estimación en un recuadro aparte
- [ ] La pantalla de recursos va primero ante riesgo alto, también con el ítem 9 positivo
- [ ] El gráfico tiene líneas en 10, 15 y 20, y un mensaje si hay una sola evaluación
- [ ] La barra inferior tiene Inicio, Seguimiento, Contenido y Ajustes
- [ ] El contenido aclara que no reemplaza la atención profesional

---

## 15. Reporte de vuelta (lo completa Claude Code)

> Completa esta sección y devuelve el archivo para actualizar el informe.

> Auditoría del 2026-12-15 sobre `alba-main` (no es un repositorio git). Evidencia en `archivo:línea`. Todos los datos y el modelo son sintéticos.

**Hallazgo general:** el código es un MVP construido sobre otro diseño, no una versión incompleta de la tesis. En particular, el modelo de ML usa los 9 ítems del PHQ-9 como predictores y predice 3 clases (bajo/moderado/alto). Esto contradice A3, RN04 y la sección 10. Antes de implementar los pendientes hay que decidir si se corrige el código o la tesis.

**Estado real por caso de uso**

| CU | Estado real | Notas |
|---|---|---|
| CU01 | Parcial | Login y registro en una sola pantalla (`app/src/screens/AuthScreen.tsx`). El consentimiento es un switch dentro del registro, y en la BD es solo `users.consent_at` (`backend/.../V1__init.sql:79`). No tiene versión, revocación, pantalla P02 ni "No acepto". No existen P03 Perfil ni P12 Ajustes. El registro pide `fullName`. El JWT vence a las 24 h |
| CU02 | Parcial | El PHQ-9 cumple: una pregunta por pantalla, 4 opciones, progreso, atrás y no deja avanzar con un ítem vacío (`FormScreen.tsx:339-411`). No hay perfil persistente: en cada evaluación se piden 7 variables en el paso 10, y no son las 12 de la tesis |
| CU03 | No cumple el diseño de la tesis | La integración funciona, con fallback (`MlClient.java`). Pero envía `phq1..phq9` al ML, usa 3 clases en vez de binario ≥ 10, tiene un timeout de 2 s, no tiene interruptor por RNF06, y la versión del modelo se guarda solo como texto en `assessments.ml_model` |
| CU04 | Parcial | El resultado muestra puntaje, nivel y la estimación en un recuadro aparte (`ResultScreen.tsx:80-132`). Los recursos son una tarjeta dentro del resultado, no una pantalla previa. Riesgo alto = ítem 9 > 0 o puntaje ≥ 20 (la tesis dice ≥ 15). No aparece SAMU 106; se indica **116 (Bomberos)** (`ResultScreen.tsx:60`). Los teléfonos solo se muestran con el ítem 9 positivo. No hay P08 Bienestar |
| CU05 | Parcial | Historial con fecha, puntaje y nivel (`HistoryScreen.tsx:272-278`). El gráfico tiene franjas de color, no líneas en 10/15/20. Falta el mensaje para cuando hay una sola evaluación. No hay PDF ni recordatorios |
| CU06 | Parcial | Hay una lista de contenido estático servida por el backend (`PsychoeducationController.java`). Se filtra por el riesgo del modelo y no por el nivel del PHQ-9. No hay pantalla de detalle (P11), mención a TCC ni aviso de que no reemplaza la atención profesional |

**Diferencias entre la tesis y el código** (valor en la tesis → valor en el código; recomendación)

- **Predictores del ML (A3, sección 10):** 12 variables no clínicas → `phq1..phq9` más 7 variables (`ml-service/app/main.py:29-45`, `MlClient.java:31-37`). Corregir el **código**; si no, el modelo tiene fuga total.
- **Etiqueta (RN04):** binaria, PHQ-9 ≥ 10 → 3 clases a partir de una severidad latente (`ml/train_benchmark.py:55`). Corregir el **código**.
- **Variables predictoras:** las 12 de la Tabla 10 → edad, sexo F/M, ciclo, horas de sueño, horas de estudio, trabaja y vive con la familia. Faltan área, ingresos, NSE, PSS-4, calidad del sueño y MSPSS. Corregir el **código** (perfil, ML y app).
- **Riesgo alto (RN03):** puntaje ≥ 15 o ítem 9 > 0 → puntaje ≥ 20 o ítem 9 > 0 (`Phq9Scoring.java:27`). Corregir el **código**.
- **Recursos de ayuda (RN06):** Línea 113 opción 5 y SAMU 106, primero → Línea 113 y "116" (Bomberos), dentro del resultado. Corregir el **código** con urgencia: el número de emergencia es incorrecto.
- **Timeout del ML (RN07):** 1.5 s → 2 s (`application.yml:22`). Corregir el **código**.
- **Sesión (RN08, A5):** 60 min → 1440 min (`application.yml:19`). Corregir el **código**.
- **Validación, selección y búsqueda del modelo:** validación anidada 5×3/3, umbral con sensibilidad ≥ 0.75, Tabla 11, baselines, Brier, IC por bootstrap y Nadeau-Bengio → hold-out del 20 % + CV de 5 particiones, hiperparámetros fijos, selección por F1 macro. Corregir el **código** cuando haya datos; con datos sintéticos sirve solo para probar el flujo.
- **Artefactos:** `modelo.joblib` + `metadata.json` (versión, fecha, umbral, n, hash) → `model.joblib` + `model_meta.json`, sin versión, fecha, umbral ni hash. Además, el modelo se copia dentro de la imagen, no se monta en un volumen de solo lectura. Corregir el **código**.
- **Operaciones del ML:** `/predict`, `/health`, `/model-info` y `/metrics` → solo `/predict` y `/health`. Corregir el **código**.
- **Base de datos:** 10 tablas en español con UUID → 2 tablas (`users`, `assessments`) con BIGSERIAL. Corregir el **código** (o la tesis, si se prefiere nombrar en inglés: decisión de forma, no de fondo).
- **API:** 16 operaciones → 5. Corregir el **código** a medida que se implementen los CU.
- **Módulos del backend:** 9 → 5 paquetes (`auth`, `assessment`, `ml`, `psychoeducation`, `config`). Corregir el **código** de forma gradual.
- **Docker Compose (Tabla 21):** servicios `db`, `ml`, `proxy`, `prometheus` y `grafana`, con los perfiles `piloto` y `observabilidad` → `postgres`, `ml-service` y `backend`, sin perfiles, sin `restart`, sin red interna, con 8000 y 8080 publicados en todas las interfaces. Además, el backend espera a que el ML esté sano para arrancar (`depends_on`), lo que contradice A2. Corregir el **código**.
- **Pruebas:** app 17 + E2E 2 y JUnit 17 → app 0, E2E 0 y JUnit 6 (solo del puntaje). Corregir la **tesis** con los números reales, o escribir las pruebas.
- **Numeración del README:** el README usa "RF07" para el gráfico, "RF09" para el PDF y "RNF07" para Prometheus. En la tesis son RF10, RF12 y RNF10. Corregir el **README**.
- **Nombre completo:** la tesis minimiza datos (sin nombre ni DNI en el perfil) → el registro pide y guarda `full_name`. Decidir: quitarlo del código o justificarlo en la tesis.

**Ítems del checklist que no se cumplen**

- El JWT vence a los 60 min: **no** (1440 min).
- Sin consentimiento vigente se devuelve `CONSENTIMIENTO_REQUERIDO`: **no existe**.
- "No acepto" cierra el flujo: **no existe**.
- El riesgo alto se calcula con RN03: **no** (≥ 20 en vez de ≥ 15).
- La evaluación y las respuestas se guardan en una sola transacción: **no** (no hay `@Transactional`; las respuestas se guardan como texto `"0,1,2,..."` en una columna).
- La respuesta trae todo en un solo payload: **parcial** (falta la leyenda de tamizaje y la lista estructurada de recursos).
- El timeout del ML es de 1.5 s: **no** (2 s; el estado es `mlAvailable=false`).
- El ML recibe solo las 12 variables y no es accesible desde fuera: **no** (recibe los ítems del PHQ-9 y el puerto 8000 está publicado).
- Están `/model-info` y `/metrics`: **no**.
- La predicción guarda la versión del modelo: **parcial** (solo el nombre, sin tabla `modelo_version`).
- Hay un mecanismo para desactivar la estimación: **no**.
- UUID e identificadores: **no** (BIGSERIAL). Flyway: **sí**.
- Están las 10 tablas: **no** (hay 2).
- Despliegue según la Tabla 21: **no** (solo cumplen `postgres:16-alpine`, los healthchecks y el volumen `pgdata`).
- El modelo está en un volumen de solo lectura: **no**.
- Prometheus recolecta cada 15 s: **no existe**.
- Los secretos van en un `.env` no versionado: **parcial** (`.gitignore` lo excluye, pero el compose y `application.yml` traen valores por defecto débiles).
- El perfil va en 2 pantallas: **no** (no hay perfil).
- Pantalla de recursos primero ante riesgo alto: **no** (es una tarjeta dentro del resultado y falta SAMU 106).
- El gráfico tiene líneas en 10, 15 y 20 y un mensaje con una sola evaluación: **parcial / no**.
- Barra inferior con Inicio, Seguimiento, Contenido y Ajustes: **no** (es un stack simple).
- El contenido aclara que no reemplaza la atención profesional: **no**.
- Leyenda "tamizaje, no diagnóstico": **parcial**. El texto es "Este resultado es orientativo y no constituye un diagnóstico." Además, frases como "Tu puntaje sugiere síntomas severos" rozan RNF07.

Sí se cumplen: BCrypt, error de login genérico (aunque el registro devuelve 409 y eso permite saber qué correos existen), rutas públicas solo `/api/auth/**` y `/actuator/health`, filtrado por usuario, RN01 y RN02, logs sin datos personales, fallback cuando el ML falla, y PHQ-9 con una pregunta por pantalla, progreso y atrás.

**Datos para el informe**
- Pruebas: app **0**, JUnit **6** (5 `@Test` + 1 `@ParameterizedTest` de 10 casos, todos en `Phq9ScoringTest`), E2E **0**. Además, el ml-service tiene 4 pruebas pytest.
- Operaciones de la API: **5**. Son `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/assessments`, `GET /api/assessments` y `GET /api/psychoeducation?risk=`. Además está `/actuator/health`, que es público.
- Numeración de las reglas de negocio en el código o la ERS: **no se usa** RN en el código. El README usa RF/RNF con otra numeración (ver arriba).
- Accesibilidad AA verificada: **parcial**.
  - Contraste de texto: los pares calculados van de 4.66:1 a 13.39:1. La única excepción es `inkFaint` sobre `primaryTint` (4.49:1), que no se usa en la práctica.
  - Contraste no textual: no cumple 3:1 en el borde de las tarjetas (1.37:1) ni en algunos puntos del gráfico.
  - Escalado de texto: no está bloqueado y las alturas son `minHeight`. El texto del gráfico SVG queda fijo en 11 px.
  - Objetivos táctiles: todos miden 44 o más.

**Pendientes implementados en esta sesión**

- Ninguno todavía. La sección 13.1 depende de la decisión sobre el diseño de ML, perfil y BD (ver "Hallazgo general").
