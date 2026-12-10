# Mis Medicamentos — cómo instalarla en tu celular

GitHub compila la app gratis por ti. No necesitas instalar nada en tu computador.

## 1. Sube el proyecto a GitHub (una sola vez)
1. Crea una cuenta en https://github.com si no tienes.
2. Arriba a la derecha: **+ → New repository**. Nombre: `MisMedicamentos`. Puede ser **Private**. Clic en **Create repository**.
3. En la página del repositorio vacío, clic en **uploading an existing file**.
4. Descomprime el zip en tu computador y **arrastra el CONTENIDO de la carpeta `MisMedicamentos`** (las carpetas `app`, `.github` y los archivos sueltos) a la página. Clic en **Commit changes**.

> Si al terminar no ves la carpeta `.github` en el repositorio (en Mac viene oculta): clic en **Add file → Create new file**, escribe como nombre `.github/workflows/build.yml`, pega el contenido del archivo `build.yml` del zip y guarda con **Commit changes**.

## 2. Espera la compilación (≈ 5–8 min)
Pestaña **Actions** del repositorio: verás "Compilar APK" en amarillo; cuando quede en verde ✔ está lista.
(Si queda en rojo ✖, ábrela, copia el error y pásamelo.)

## 3. Instala en el celular
1. En el celular abre tu repositorio en GitHub (inicia sesión en el navegador) → **Releases** (en la columna derecha) → descarga **MisMedicamentos.apk**.
2. Ábrelo. Android pedirá permitir "instalar apps desconocidas" para el navegador: acéptalo.
3. Si Play Protect muestra un aviso, elige **Instalar de todas formas** (es normal en apps que no vienen de la Play Store).

## 4. Primer uso (importante para que los avisos lleguen)
- Acepta el permiso de **notificaciones**.
- Ajustes del teléfono → Apps → Mis Medicamentos → **Batería → Sin restricciones**. En Xiaomi, Huawei, Samsung y Motorola esto evita que el sistema bloquee los recordatorios.
- En la pantalla "Hoy" toca **Activar** en "Ventana emergente mientras usas el celular" y enciende **Mostrar sobre otras apps**. Sin esto, la ventana solo aparece con el celular bloqueado o al tocar la notificación.
- En Xiaomi (MIUI/HyperOS) además: Ajustes → Apps → Mis Medicamentos → Otros permisos → activa **Mostrar ventanas emergentes en segundo plano** y **Mostrar en pantalla de bloqueo**.

## Actualizar la app
Cada vez que subas cambios al repositorio, GitHub genera una versión nueva en Releases. Se instala encima de la anterior sin perder tus datos.

## Qué incluye
- Medicamentos con dosis, presentación, indicaciones y color.
- Varios horarios por día; todos los días o días específicos; fecha de inicio y fin del tratamiento.
- Recordatorio a la hora exacta con botones **Tomado**, **Posponer 10 min** y **Omitir**.
- Pantalla "Hoy" con progreso, tomas atrasadas y navegación entre días.
- Inventario: descuenta al tomar, calcula para cuántos días alcanza, avisa cuando queda poco y tiene un botón para reabastecer.
- Historial de 30 días y cumplimiento de los últimos 7 días.
- Los recordatorios se reprograman solos al reiniciar el teléfono.
- Todo se guarda solo en tu teléfono.
