-- The app addresses students with "tú"; the V2 seed used "usted". Rewrite the content in the same register.

UPDATE contenido_psicoeducativo SET
 body = E'Cuando el ánimo baja, solemos hacer menos cosas, y eso puede mantener el decaimiento. La activación conductual propone empezar por la acción, aunque la motivación todavía no llegue.\n\n1. Haz una lista de actividades que te gustaban o te daban sensación de logro (caminar, llamar a un amigo, cocinar, escuchar música).\n2. Elige una muy pequeña para hoy y fija la hora.\n3. Al terminar, anota cómo te sentiste del 0 al 10.\n4. Aumenta de a poco la cantidad y la dificultad de las actividades.\n\nObservar qué actividades mejoran tu ánimo te permite repetirlas con más frecuencia.'
WHERE title = 'Activación conductual: pequeñas actividades que suman';

UPDATE contenido_psicoeducativo SET
 body = E'La reestructuración cognitiva parte de que la forma de interpretar una situación influye en lo que sentimos.\n\n1. Describe la situación en una frase.\n2. Anota el pensamiento automático que apareció y la emoción asociada, con su intensidad de 0 a 100.\n3. Busca evidencia a favor y en contra de ese pensamiento.\n4. Escribe un pensamiento alternativo más equilibrado y vuelve a calificar la emoción.\n\nPractica con una situación a la vez; con la repetición se vuelve más sencillo.'
WHERE title = 'Registro de pensamientos: mirar la situación con más equilibrio';

UPDATE contenido_psicoeducativo SET
 body = E'Dormir poco o mal afecta el ánimo y la concentración. Estas pautas, usadas en la terapia cognitivo conductual del insomnio, pueden ayudar.\n\n1. Acuéstate y levántate a horas similares todos los días.\n2. Evita pantallas, cafeína y comidas pesadas en las horas previas a dormir.\n3. Usa la cama solo para dormir; si no concilias el sueño en unos 20 minutos, levántate y haz algo tranquilo.\n4. Procura luz natural en la mañana y actividad física durante el día.\n\nSi los problemas de sueño persisten, consulta con un profesional de salud.'
WHERE title = 'Higiene del sueño: rutinas para descansar mejor';

UPDATE contenido_psicoeducativo SET
 body = E'La respiración lenta activa la respuesta de relajación del cuerpo.\n\n1. Siéntate cómodamente y apoya una mano sobre el abdomen.\n2. Inspira por la nariz contando hasta 4, sintiendo cómo se eleva el abdomen.\n3. Exhala por la boca contando hasta 6.\n4. Repite durante 5 minutos.\n\nPuedes complementarlo tensando y soltando por turnos grupos de músculos (manos, brazos, hombros, piernas) durante unos segundos cada uno. Practícalo a diario, no solo en momentos difíciles.'
WHERE title = 'Respiración lenta y relajación muscular';

UPDATE contenido_psicoeducativo SET
 title = 'Organiza tus tareas: resolución de problemas paso a paso',
 body = E'La sensación de estar desbordado suele mejorar al convertir el problema en pasos concretos.\n\n1. Define el problema con precisión (por ejemplo, "tengo tres entregas esta semana").\n2. Anota todas las opciones que se te ocurran, sin juzgarlas.\n3. Elige la más viable y divídela en tareas pequeñas con fecha.\n4. Estudia en bloques de 25 a 45 minutos con pausas cortas.\n5. Revisa al final de la semana qué funcionó y qué ajustar.'
WHERE title = 'Organice sus tareas: resolución de problemas paso a paso';

UPDATE contenido_psicoeducativo SET
 title = 'Apóyate en tu red y conoce cuándo pedir ayuda profesional',
 body = E'Compartir lo que sientes con alguien de confianza puede aliviar la carga. Buscar ayuda es una señal de cuidado, no de debilidad.\n\n1. Identifica a dos o tres personas con quienes puedas conversar.\n2. Diles concretamente qué necesitas (ser escuchado, compañía, ayuda con una tarea).\n3. Si los malestares duran más de dos semanas o afectan tus estudios, tu sueño o tu vida diaria, consulta con un profesional de salud mental o con el servicio de bienestar universitario.\n4. Si tienes pensamientos de hacerte daño, comunícate de inmediato con la Línea 113, opción 5 (24 horas), o con el SAMU al 106 en una emergencia.'
WHERE title = 'Apóyese en su red y conozca cuándo pedir ayuda profesional';

UPDATE contenido_psicoeducativo SET
 summary = 'Anotar cada día cómo te sientes ayuda a reconocer patrones y a evaluar tus avances.',
 body = E'El autorregistro es una herramienta básica de la terapia cognitivo conductual.\n\n1. Cada noche califica tu ánimo del 0 al 10.\n2. Anota las actividades principales del día y el momento en que te sentiste mejor o peor.\n3. Al cabo de una semana, revisa qué situaciones, hábitos o personas se relacionan con los mejores días.\n4. Usa esa información para planificar más actividades que te hacen bien.\n\nPuedes complementar este registro con la evaluación periódica de la aplicación.'
WHERE title = 'Autorregistro del estado de ánimo';

UPDATE contenido_psicoeducativo SET
 body = E'Si tu resultado indica un malestar importante, no estás solo o sola y existen opciones de apoyo.\n\n1. Habla hoy con alguien de confianza y cuéntale cómo te sientes.\n2. Procura comer, dormir y moverte con la mayor regularidad posible, sin exigirte de más.\n3. Evita el alcohol y otras sustancias, que pueden empeorar el ánimo.\n4. Solicita una evaluación con un profesional de salud mental; puedes iniciar el contacto con Bienestar Universitario desde la aplicación.\n5. Ante pensamientos de hacerte daño, llama a la Línea 113, opción 5 (24 horas), o al SAMU 106 en una emergencia.'
WHERE title = 'Cuando el malestar es intenso: cuidarse y pedir ayuda';
