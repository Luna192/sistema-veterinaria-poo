# Sistema de Gestión Veterinaria — Reglas de negocio

Versión final — 17 de diciembre de 2026.

## 1. Clientes y mascotas

- **RN-CLI-01.** Un cliente puede registrarse sin mascotas.
- **RN-CLI-02.** Nombre, apellido y DNI obligatorios.
- **RN-CLI-03.** Al menos un medio de contacto válido: teléfono o correo electrónico.
- **RN-CLI-04.** Una actualización de contacto inválida conserva los datos anteriores.
- **RN-MAS-01.** Cada mascota pertenece a un cliente y se registra mediante este.
- **RN-MAS-02.** Número de ficha único; los nombres pueden repetirse.
- **RN-MAS-03.** Nombre, especie y fecha de nacimiento obligatorios; raza opcional.
- **RN-MAS-04.** Fecha de nacimiento no futura.
- **RN-MAS-06.** Una edición inválida conserva todos los datos anteriores.
- **RN-MAS-07.** La baja lógica conserva el historial e impide nuevas atenciones y modificaciones.

## 2. Veterinarios y servicios

- **RN-VET-01.** Consulta médica y vacunación requieren veterinario.
- **RN-VET-02.** Guardería y peluquería no requieren veterinario ni ocupan su agenda.
- **RN-VET-03.** Las especialidades son informativas y no restringen prestaciones.
- **RN-SER-01.** Nombre obligatorio, precio no negativo y duración positiva.
- **RN-SER-03.** Cada detalle conserva precio y duración de la reserva, aunque cambie el servicio.
- **RN-SER-04.** El servicio de vacunación permite calcular su importe incluso sin turno.
- **RN-PEL-01.** Peluquería admite únicamente perros y gatos.
- **RN-PEL-02.** Las indicaciones de peluquería son observaciones opcionales.

## 3. Turnos y horarios

- **RN-TUR-01.** Un turno corresponde a una mascota activa y contiene uno o más servicios.
- **RN-TUR-02.** Cada turno tiene un único inicio.
- **RN-TUR-03.** Los servicios se ejecutan consecutivamente en el orden registrado.
- **RN-TUR-04.** La duración total es la suma de las duraciones de los detalles.
- **RN-TUR-05.** La finalización es el inicio más la duración total.
- **RN-TUR-06.** El importe total es la suma de los precios históricos de los detalles.
- **RN-TUR-07.** No puede repetirse la misma identidad de servicio en un turno.
- **RN-TUR-08.** Cada detalle pertenece a un único turno.
- **RN-TUR-09.** El veterinario solo queda ocupado durante los servicios que requieren su participación.
- **RN-TUR-10.** No se permiten prestaciones superpuestas del mismo veterinario ni atenciones incompatibles de la misma mascota.
- **RN-TUR-11.** Los intervalos contiguos no se solapan.
- **RN-TUR-12.** Los turnos cancelados liberan sus horarios.

## 4. Estados y cancelación

- **RN-EST-01.** Estado inicial: `PENDIENTE`.
- **RN-EST-02.** Solo un turno pendiente puede confirmarse.
- **RN-EST-03.** Solo un turno confirmado puede marcarse `ATENDIDO`.
- **RN-EST-04.** Solo se cancelan turnos pendientes o confirmados con más de 24 horas de anticipación.
- **RN-EST-05.** Exactamente 24 horas o menos: cancelación rechazada.
- **RN-EST-06.** Atendido y cancelado son estados terminales.
- **RN-EST-07.** La cancelación conserva el registro.
- **RN-EST-08.** No se puede marcar atendido antes del inicio; sí confirmar reservas futuras.

## 5. Información médica

- **RN-MED-01.** Diagnóstico y tratamiento se registran en el detalle de consulta.
- **RN-MED-02.** Solo los servicios que requieren registro médico admiten resultados clínicos.
- **RN-MED-03.** Se exige diagnóstico válido antes de marcar atendido un turno con consulta.
- **RN-MED-04.** Se admite «sin alteraciones» cuando corresponda.
- **RN-MED-05.** Tratamiento opcional.
- **RN-MED-06.** El historial reúne turnos y aplicaciones de vacunas, conservando antecedentes.
- **RN-MED-07.** Diagnóstico y tratamiento solo desde el inicio del turno; observaciones de reserva permitidas antes.

## 6. Vacunación

- **RN-VAC-01.** Nombre comercial, enfermedad que previene y periodicidad positiva en meses.
- **RN-VAC-02.** Cada aplicación identifica mascota, vacuna, veterinario y fecha.
- **RN-VAC-03.** Fecha no futura ni anterior al nacimiento.
- **RN-VAC-04.** Próxima dosis: fecha de aplicación más periodicidad.
- **RN-VAC-05.** Vigencia hasta el día anterior a la próxima dosis.
- **RN-VAC-06.** El día de la próxima dosis se considera vencida.
- **RN-VAC-07.** Se rechaza una nueva aplicación de la misma vacuna mientras la anterior siga vigente.
- **RN-VAC-08.** Se consulta la última aplicación de la mascota y vacuna, con o sin turno.
- **RN-VAC-09.** Registro directo o asociado a turno.
- **RN-VAC-10.** Con turno, se vincula al detalle de vacunación y utiliza el veterinario asignado.
- **RN-VAC-11.** Una sola aplicación por detalle.
- **RN-VAC-13.** El registro directo no guarda importe en la aplicación ni registra un pago.
- **RN-VAC-14.** Con turno, el precio histórico del detalle integra el importe total.
- **RN-VAC-15.** No se gestionan pagos independientes.
- **RN-VAC-16.** Alerta de vencimiento configurable, 30 días por defecto.
- **RN-VAC-17.** Con turno, solo se registra la aplicación desde su inicio y con estado confirmado. Sin turno, rigen las validaciones propias de mascota, vacuna, veterinario y fecha.

## 7. Guardería

- **RN-GUA-01.** Máximo 10 mascotas simultáneamente.
- **RN-GUA-02.** La reserva establece ingreso y salida prevista; esta determina el fin de la ocupación.
- **RN-GUA-03.** Se comprueba disponibilidad durante todo el intervalo solicitado.
- **RN-GUA-04.** Se rechaza cualquier reserva que supere la capacidad en algún momento.
- **RN-GUA-05.** Una mascota no puede tener reservas de guardería superpuestas.
- **RN-GUA-06.** Una reserva cancelada libera el espacio.
- **RN-GUA-07.** Estadías contiguas pueden utilizar el mismo lugar.
- **RN-GUA-08.** Cupo por intervalos horarios, no por total diario de admisiones.
- **RN-GUA-09.** La mascota no puede recibir otros servicios durante la estadía.
- **RN-GUA-10.** Ingreso y retiro el mismo día, entre las 08:00 y las 21:00; retiro a las 21:00 permitido y duración positiva.
- **RN-GUA-11.** El usuario selecciona el retiro; el sistema calcula la duración desde el ingreso efectivo, considerando servicios anteriores. Al cambiar inicio u orden, conserva el retiro y recalcula la duración, rechazando intervalos inválidos. El formulario muestra horas y minutos.

## 8. Decisiones de diseño y alcance

Se conservan los identificadores originales para mantener la trazabilidad, aunque estas decisiones no constituyen reglas de negocio estrictas.

- **RN-MAS-05.** El peso no forma parte del modelo actual.
- **RN-SER-02.** `Servicio` es una clase abstracta cuyas subclases definen su comportamiento.
- **RN-TUR-13.** Los horarios individuales de `DetalleTurno` se derivan acumulando las duraciones anteriores; no se almacenan como horarios independientes.
- **RN-VAC-12.** `AplicacionVacuna` registra información sanitaria y no implementa `Facturable`. `Servicio` y `Turno` sí implementan ese contrato.
