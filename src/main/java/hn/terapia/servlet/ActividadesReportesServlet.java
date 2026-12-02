package hn.terapia.servlet;

import hn.terapia.config.DBConnection;
import hn.terapia.dao.UsuarioDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@WebServlet({"/actividades", "/reportes"})
public class ActividadesReportesServlet extends HttpServlet {
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    private void cargarDatosActividades(HttpServletRequest req) {
        List<Map<String, Object>> pacientes = new ArrayList<>();
        List<Map<String, Object>> catalogo = new ArrayList<>();
        List<Map<String, Object>> registros = new ArrayList<>();

        try {
            req.setAttribute("especialistas", usuarioDAO.listarEspecialistasActivos());
            try (Connection con = DBConnection.getConnection()) {
                try (PreparedStatement ps = con.prepareStatement("SELECT id_paciente, nombre_completo FROM pacientes WHERE activo = 1 ORDER BY nombre_completo ASC");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> p = new HashMap<>();
                        p.put("idPaciente", rs.getInt("id_paciente"));
                        p.put("nombreCompleto", rs.getString("nombre_completo"));
                        pacientes.add(p);
                    }
                }

                try (PreparedStatement ps = con.prepareStatement("SELECT id_actividad, nombre, categoria FROM catalogo_actividades ORDER BY nombre ASC");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> a = new HashMap<>();
                        a.put("idActividad", rs.getInt("id_actividad"));
                        a.put("nombre", rs.getString("nombre"));
                        a.put("categoria", rs.getString("categoria"));
                        catalogo.add(a);
                    }
                }

                String sqlReg = "SELECT TOP 30 r.fecha_actividad, p.nombre_completo AS paciente, "
                        + "u.nombre_completo AS especialista, c.nombre AS actividad, r.nivel_avance, r.observaciones "
                        + "FROM registro_actividades r "
                        + "INNER JOIN pacientes p ON r.id_paciente = p.id_paciente "
                        + "INNER JOIN usuarios u ON r.id_especialista = u.id_usuario "
                        + "INNER JOIN catalogo_actividades c ON r.id_actividad = c.id_actividad "
                        + "ORDER BY r.fecha_actividad DESC, r.id_registro DESC";
                try (PreparedStatement ps = con.prepareStatement(sqlReg);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> r = new HashMap<>();
                        r.put("fecha", rs.getDate("fecha_actividad").toString());
                        r.put("paciente", rs.getString("paciente"));
                        r.put("especialista", rs.getString("especialista"));
                        r.put("actividad", rs.getString("actividad"));
                        r.put("nivelAvance", rs.getString("nivel_avance"));
                        r.put("observaciones", rs.getString("observaciones"));
                        registros.add(r);
                    }
                }
            }
        } catch (Exception e) {
            req.setAttribute("error", "Error cargando datos de actividades: " + e.getMessage());
        }

        req.setAttribute("pacientes", pacientes);
        req.setAttribute("catalogoActividades", catalogo);
        req.setAttribute("registrosActividades", registros);
    }

    private void cargarDatosReportes(HttpServletRequest req) {
        LocalDate hoy = LocalDate.now();
        LocalDate lunesActual = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate domingoActual = hoy.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));

        LocalDate fechaSemanaInicio = lunesActual;
        LocalDate fechaSemanaFin = domingoActual;
        int idEspecialistaSemanal = 0;
        int idPacienteSemanal = 0;

        int mesSeleccionado = hoy.getMonthValue();
        int anioSeleccionado = hoy.getYear();
        int idEspecialistaFiltro = 0;
        int idPacienteSemestral = 0;

        try {
            if (req.getParameter("semanaInicio") != null && !req.getParameter("semanaInicio").isBlank()) {
                fechaSemanaInicio = LocalDate.parse(req.getParameter("semanaInicio"));
            }
            if (req.getParameter("semanaFin") != null && !req.getParameter("semanaFin").isBlank()) {
                fechaSemanaFin = LocalDate.parse(req.getParameter("semanaFin"));
            }
            if (req.getParameter("idEspecialistaSemanal") != null && !req.getParameter("idEspecialistaSemanal").isBlank()) {
                idEspecialistaSemanal = Integer.parseInt(req.getParameter("idEspecialistaSemanal"));
            }
            if (req.getParameter("idPacienteSemanal") != null && !req.getParameter("idPacienteSemanal").isBlank()) {
                idPacienteSemanal = Integer.parseInt(req.getParameter("idPacienteSemanal"));
            }
            if (req.getParameter("mes") != null && !req.getParameter("mes").isBlank()) {
                mesSeleccionado = Integer.parseInt(req.getParameter("mes"));
            }
            if (req.getParameter("anio") != null && !req.getParameter("anio").isBlank()) {
                anioSeleccionado = Integer.parseInt(req.getParameter("anio"));
            }
            if (req.getParameter("idEspecialista") != null && !req.getParameter("idEspecialista").isBlank()) {
                idEspecialistaFiltro = Integer.parseInt(req.getParameter("idEspecialista"));
            }
            if (req.getParameter("idPaciente") != null && !req.getParameter("idPaciente").isBlank()) {
                idPacienteSemestral = Integer.parseInt(req.getParameter("idPaciente"));
            }
        } catch (Exception ignored) {}

        req.setAttribute("semanaInicio", fechaSemanaInicio.toString());
        req.setAttribute("semanaFin", fechaSemanaFin.toString());
        req.setAttribute("idEspecialistaSemanal", idEspecialistaSemanal);
        req.setAttribute("idPacienteSemanal", idPacienteSemanal);

        req.setAttribute("mesSeleccionado", mesSeleccionado);
        req.setAttribute("anioSeleccionado", anioSeleccionado);
        req.setAttribute("idEspecialistaFiltro", idEspecialistaFiltro);
        req.setAttribute("idPacienteSemestral", idPacienteSemestral);

        List<Map<String, Object>> reporteSemanal = new ArrayList<>();
        List<Map<String, Object>> reporteMensual = new ArrayList<>();
        List<Map<String, Object>> reporteSemestral = new ArrayList<>();
        Map<String, Integer> resumenNiveles = new LinkedHashMap<>();
        resumenNiveles.put("Inicial", 0);
        resumenNiveles.put("En Progreso", 0);
        resumenNiveles.put("Logrado", 0);
        resumenNiveles.put("Sobresaliente", 0);

        Map<String, Object> infoPacienteSemestral = null;

        try (Connection con = DBConnection.getConnection()) {
            // 1. Reporte Semanal
            StringBuilder sqlSemanal = new StringBuilder(
                "SELECT r.id_registro, r.fecha_actividad, p.id_paciente, p.nombre_completo AS paciente, "
                + "u.nombre_completo AS especialista, c.nombre AS actividad, c.categoria, "
                + "r.nivel_avance, r.observaciones "
                + "FROM registro_actividades r "
                + "INNER JOIN pacientes p ON r.id_paciente = p.id_paciente "
                + "INNER JOIN usuarios u ON r.id_especialista = u.id_usuario "
                + "INNER JOIN catalogo_actividades c ON r.id_actividad = c.id_actividad "
                + "WHERE r.fecha_actividad BETWEEN ? AND ? "
            );
            if (idEspecialistaSemanal > 0) {
                sqlSemanal.append("AND r.id_especialista = ? ");
            }
            if (idPacienteSemanal > 0) {
                sqlSemanal.append("AND r.id_paciente = ? ");
            }
            sqlSemanal.append("ORDER BY r.fecha_actividad ASC, r.id_registro ASC");

            try (PreparedStatement ps = con.prepareStatement(sqlSemanal.toString())) {
                int idx = 1;
                ps.setDate(idx++, java.sql.Date.valueOf(fechaSemanaInicio));
                ps.setDate(idx++, java.sql.Date.valueOf(fechaSemanaFin));
                if (idEspecialistaSemanal > 0) ps.setInt(idx++, idEspecialistaSemanal);
                if (idPacienteSemanal > 0) ps.setInt(idx++, idPacienteSemanal);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> fila = new HashMap<>();
                        fila.put("idRegistro", rs.getInt("id_registro"));
                        fila.put("fecha", rs.getDate("fecha_actividad").toString());
                        fila.put("idPaciente", rs.getInt("id_paciente"));
                        fila.put("paciente", rs.getString("paciente"));
                        fila.put("especialista", rs.getString("especialista"));
                        fila.put("actividad", rs.getString("actividad"));
                        fila.put("categoria", rs.getString("categoria"));
                        fila.put("nivelAvance", rs.getString("nivel_avance"));
                        fila.put("observaciones", rs.getString("observaciones"));
                        reporteSemanal.add(fila);
                    }
                }
            }

            // 2. Reporte Mensual
            StringBuilder sqlMensual = new StringBuilder(
                "SELECT r.fecha_actividad, p.id_paciente, p.nombre_completo AS paciente, "
                + "u.nombre_completo AS especialista, c.nombre AS actividad, c.categoria, "
                + "r.nivel_avance, r.observaciones "
                + "FROM registro_actividades r "
                + "INNER JOIN pacientes p ON r.id_paciente = p.id_paciente "
                + "INNER JOIN usuarios u ON r.id_especialista = u.id_usuario "
                + "INNER JOIN catalogo_actividades c ON r.id_actividad = c.id_actividad "
                + "WHERE MONTH(r.fecha_actividad) = ? AND YEAR(r.fecha_actividad) = ? "
            );
            if (idEspecialistaFiltro > 0) {
                sqlMensual.append("AND r.id_especialista = ? ");
            }
            sqlMensual.append("ORDER BY r.fecha_actividad DESC, r.id_registro DESC");

            try (PreparedStatement ps = con.prepareStatement(sqlMensual.toString())) {
                ps.setInt(1, mesSeleccionado);
                ps.setInt(2, anioSeleccionado);
                if (idEspecialistaFiltro > 0) {
                    ps.setInt(3, idEspecialistaFiltro);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> fila = new HashMap<>();
                        fila.put("fecha", rs.getDate("fecha_actividad").toString());
                        fila.put("idPaciente", rs.getInt("id_paciente"));
                        fila.put("paciente", rs.getString("paciente"));
                        fila.put("especialista", rs.getString("especialista"));
                        fila.put("actividad", rs.getString("actividad"));
                        fila.put("categoria", rs.getString("categoria"));
                        fila.put("nivelAvance", rs.getString("nivel_avance"));
                        fila.put("observaciones", rs.getString("observaciones"));
                        reporteMensual.add(fila);
                    }
                }
            }

            // 3. Reporte Semestral (ultimos 6 meses)
            if (idPacienteSemestral > 0) {
                String sqlPacInfo = "SELECT TOP 1 p.nombre_completo, p.fecha_nacimiento, p.nombre_encargado, "
                        + "p.telefono_encargado, p.diagnostico_inicial, pl.nombre AS plan_nombre, "
                        + "pl.sesiones_mes, pl.precio_lempiras, u.nombre_completo AS especialista "
                        + "FROM pacientes p "
                        + "LEFT JOIN matriculas m ON p.id_paciente = m.id_paciente AND m.estado = 'ACTIVA' "
                        + "LEFT JOIN planes pl ON m.id_plan = pl.id_plan "
                        + "LEFT JOIN usuarios u ON m.id_especialista = u.id_usuario "
                        + "WHERE p.id_paciente = ? ORDER BY m.id_matricula DESC";
                try (PreparedStatement ps = con.prepareStatement(sqlPacInfo)) {
                    ps.setInt(1, idPacienteSemestral);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            infoPacienteSemestral = new HashMap<>();
                            infoPacienteSemestral.put("nombre", rs.getString("nombre_completo"));
                            infoPacienteSemestral.put("fechaNacimiento", rs.getDate("fecha_nacimiento").toString());
                            infoPacienteSemestral.put("encargado", rs.getString("nombre_encargado"));
                            infoPacienteSemestral.put("telefono", rs.getString("telefono_encargado"));
                            infoPacienteSemestral.put("diagnostico", rs.getString("diagnostico_inicial"));
                            infoPacienteSemestral.put("planNombre", rs.getString("plan_nombre"));
                            infoPacienteSemestral.put("sesionesMes", rs.getObject("sesiones_mes"));
                            infoPacienteSemestral.put("precioLempiras", rs.getBigDecimal("precio_lempiras"));
                            infoPacienteSemestral.put("especialista", rs.getString("especialista"));
                        }
                    }
                }

                LocalDate hace6Meses = hoy.minusMonths(6);
                String sqlSem = "SELECT r.fecha_actividad, u.nombre_completo AS especialista, "
                        + "c.nombre AS actividad, c.categoria, r.nivel_avance, r.observaciones "
                        + "FROM registro_actividades r "
                        + "INNER JOIN usuarios u ON r.id_especialista = u.id_usuario "
                        + "INNER JOIN catalogo_actividades c ON r.id_actividad = c.id_actividad "
                        + "WHERE r.id_paciente = ? AND r.fecha_actividad >= ? "
                        + "ORDER BY r.fecha_actividad ASC, r.id_registro ASC";
                try (PreparedStatement ps = con.prepareStatement(sqlSem)) {
                    ps.setInt(1, idPacienteSemestral);
                    ps.setDate(2, java.sql.Date.valueOf(hace6Meses));
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            Map<String, Object> fila = new HashMap<>();
                            String nivel = rs.getString("nivel_avance");
                            fila.put("fecha", rs.getDate("fecha_actividad").toString());
                            fila.put("especialista", rs.getString("especialista"));
                            fila.put("actividad", rs.getString("actividad"));
                            fila.put("categoria", rs.getString("categoria"));
                            fila.put("nivelAvance", nivel);
                            fila.put("observaciones", rs.getString("observaciones"));
                            reporteSemestral.add(fila);
                            resumenNiveles.put(nivel, resumenNiveles.getOrDefault(nivel, 0) + 1);
                        }
                    }
                }
            }
        } catch (Exception e) {
            req.setAttribute("error", "Error generando reportes: " + e.getMessage());
        }

        req.setAttribute("reporteSemanal", reporteSemanal);
        req.setAttribute("reporteMensual", reporteMensual);
        req.setAttribute("reporteSemestral", reporteSemestral);
        req.setAttribute("resumenNiveles", resumenNiveles);
        req.setAttribute("infoPacienteSemestral", infoPacienteSemestral);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        cargarDatosActividades(req);
        if ("/reportes".equals(path)) {
            cargarDatosReportes(req);
            req.getRequestDispatcher("/WEB-INF/views/reportes.jsp").forward(req, resp);
        } else {
            req.getRequestDispatcher("/WEB-INF/views/actividades.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String sql = "INSERT INTO registro_actividades (id_paciente, id_especialista, id_actividad, fecha_actividad, nivel_avance, observaciones) VALUES (?,?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, Integer.parseInt(req.getParameter("idPaciente")));
            ps.setInt(2, Integer.parseInt(req.getParameter("idEspecialista")));
            ps.setInt(3, Integer.parseInt(req.getParameter("idActividad")));
            ps.setDate(4, java.sql.Date.valueOf(req.getParameter("fechaActividad")));
            ps.setString(5, req.getParameter("nivelAvance"));
            ps.setString(6, req.getParameter("observaciones"));
            ps.executeUpdate();
            req.setAttribute("mensaje", "Actividad registrada y vinculada al historial semestral del paciente.");
        } catch (Exception e) {
            req.setAttribute("error", "Error al registrar actividad: " + e.getMessage());
        }
        cargarDatosActividades(req);
        req.getRequestDispatcher("/WEB-INF/views/actividades.jsp").forward(req, resp);
    }
}
