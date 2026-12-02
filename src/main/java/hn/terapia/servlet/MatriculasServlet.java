package hn.terapia.servlet;

import hn.terapia.config.DBConnection;
import hn.terapia.dao.PlanDAO;
import hn.terapia.dao.UsuarioDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import java.time.LocalTime;
import java.util.*;

@WebServlet("/matriculas")
public class MatriculasServlet extends HttpServlet {
    private final PlanDAO planDAO = new PlanDAO();
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();

    private void cargarCatalogos(HttpServletRequest req) {
        try {
            req.setAttribute("planesActivos", planDAO.listarActivos());
            req.setAttribute("especialistas", usuarioDAO.listarEspecialistasActivos());

            List<Map<String, Object>> matriculas = new ArrayList<>();
            List<Map<String, Object>> ocupacionesActivas = new ArrayList<>();

            try (Connection con = DBConnection.getConnection()) {
                // Ocupaciones activas para validacion en tiempo real (sin bloquear)
                String sqlOcup = "SELECT m.id_especialista, p.nombre_completo AS paciente, "
                        + "h.dia_semana, CONVERT(VARCHAR(5), h.hora_inicio, 108) AS hora_inicio, "
                        + "CONVERT(VARCHAR(5), h.hora_fin, 108) AS hora_fin "
                        + "FROM matriculas m "
                        + "INNER JOIN pacientes p ON m.id_paciente = p.id_paciente "
                        + "INNER JOIN horarios_especialistas h ON m.id_horario = h.id_horario "
                        + "WHERE m.estado = 'ACTIVA'";
                try (PreparedStatement ps = con.prepareStatement(sqlOcup);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> o = new HashMap<>();
                        o.put("idEspecialista", rs.getInt("id_especialista"));
                        o.put("paciente", rs.getString("paciente"));
                        o.put("dia", rs.getString("dia_semana"));
                        o.put("inicio", rs.getString("hora_inicio"));
                        o.put("fin", rs.getString("hora_fin"));
                        ocupacionesActivas.add(o);
                    }
                }

                String sqlM = "SELECT TOP 15 p.nombre_completo AS paciente, u.nombre_completo AS especialista, "
                        + "pl.nombre AS plan_nombre, h.dia_semana, CONVERT(VARCHAR(5), h.hora_inicio, 108) AS hora_inicio, "
                        + "CONVERT(VARCHAR(5), h.hora_fin, 108) AS hora_fin, m.monto_mensual, m.estado "
                        + "FROM matriculas m "
                        + "INNER JOIN pacientes p ON m.id_paciente = p.id_paciente "
                        + "INNER JOIN usuarios u ON m.id_especialista = u.id_usuario "
                        + "INNER JOIN planes pl ON m.id_plan = pl.id_plan "
                        + "INNER JOIN horarios_especialistas h ON m.id_horario = h.id_horario "
                        + "ORDER BY m.id_matricula DESC";
                try (PreparedStatement ps = con.prepareStatement(sqlM);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("paciente", rs.getString("paciente"));
                        m.put("especialista", rs.getString("especialista"));
                        m.put("plan", rs.getString("plan_nombre"));
                        m.put("horario", rs.getString("dia_semana") + " " + rs.getString("hora_inicio") + "-" + rs.getString("hora_fin"));
                        m.put("monto", rs.getBigDecimal("monto_mensual"));
                        m.put("estado", rs.getString("estado"));
                        matriculas.add(m);
                    }
                }
            }
            req.setAttribute("ocupacionesActivas", ocupacionesActivas);
            req.setAttribute("matriculasRecientes", matriculas);
        } catch (Exception e) {
            req.setAttribute("error", "Error cargando datos de matriculas: " + e.getMessage());
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        cargarCatalogos(req);
        req.getRequestDispatcher("/WEB-INF/views/matriculas.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try (Connection con = DBConnection.getConnection()) {
            int idPlan = Integer.parseInt(req.getParameter("idPlan"));
            int idEspecialista = Integer.parseInt(req.getParameter("idEspecialista"));
            String diaSemana = req.getParameter("diaSemana");
            String horaInicioStr = req.getParameter("horaInicio");
            String horaFinStr = req.getParameter("horaFin");

            LocalTime horaInicio = LocalTime.parse(horaInicioStr);
            LocalTime horaFin = LocalTime.parse(horaFinStr);

            if (!horaFin.isAfter(horaInicio)) {
                req.setAttribute("error", "La hora final debe ser mayor que la hora inicial.");
                cargarCatalogos(req);
                req.getRequestDispatcher("/WEB-INF/views/matriculas.jsp").forward(req, resp);
                return;
            }

            // Validar que el plan este activo
            try (PreparedStatement ps = con.prepareStatement("SELECT activo FROM planes WHERE id_plan = ?")) {
                ps.setInt(1, idPlan);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || !rs.getBoolean("activo")) {
                        req.setAttribute("advertencia", "El plan seleccionado no esta activo. Seleccione un plan activo.");
                        cargarCatalogos(req);
                        req.getRequestDispatcher("/WEB-INF/views/matriculas.jsp").forward(req, resp);
                        return;
                    }
                }
            }

            // Verificar cruce de horario con el mismo especialista (SOLO ADVERTENCIA, NO BLOQUEA)
            String advertenciaCruce = null;
            String sqlCruce = "SELECT p.nombre_completo AS paciente, u.nombre_completo AS especialista, "
                    + "CONVERT(VARCHAR(5), h.hora_inicio, 108) AS inicio, CONVERT(VARCHAR(5), h.hora_fin, 108) AS fin "
                    + "FROM matriculas m "
                    + "INNER JOIN pacientes p ON m.id_paciente = p.id_paciente "
                    + "INNER JOIN usuarios u ON m.id_especialista = u.id_usuario "
                    + "INNER JOIN horarios_especialistas h ON m.id_horario = h.id_horario "
                    + "WHERE m.id_especialista = ? AND h.dia_semana = ? AND m.estado = 'ACTIVA' "
                    + "AND (CAST(? AS TIME) < h.hora_fin AND CAST(? AS TIME) > h.hora_inicio)";
            try (PreparedStatement ps = con.prepareStatement(sqlCruce)) {
                ps.setInt(1, idEspecialista);
                ps.setString(2, diaSemana);
                ps.setString(3, horaInicio.toString());
                ps.setString(4, horaFin.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    List<String> conflictos = new ArrayList<>();
                    String nombreEsp = "";
                    while (rs.next()) {
                        nombreEsp = rs.getString("especialista");
                        conflictos.add(rs.getString("paciente") + " (" + rs.getString("inicio") + " - " + rs.getString("fin") + ")");
                    }
                    if (!conflictos.isEmpty()) {
                        advertenciaCruce = "Advertencia: El especialista " + nombreEsp
                                + " ya tenia asignado en " + diaSemana + " a: " + String.join(", ", conflictos)
                                + ". La matricula se guardo de todas formas.";
                    }
                }
            }

            con.setAutoCommit(false);

            // 1. Insertar Paciente
            int idPaciente = 0;
            String sqlPac = "INSERT INTO pacientes (nombre_completo, fecha_nacimiento, nombre_encargado, telefono_encargado, diagnostico_inicial) VALUES (?,?,?,?,?)";
            try (PreparedStatement ps = con.prepareStatement(sqlPac, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, req.getParameter("nombrePaciente"));
                ps.setDate(2, java.sql.Date.valueOf(req.getParameter("fechaNacimiento")));
                ps.setString(3, req.getParameter("nombreEncargado"));
                ps.setString(4, req.getParameter("telefonoEncargado"));
                ps.setString(5, req.getParameter("diagnostico"));
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) idPaciente = rs.getInt(1);
                }
            }

            // 2. Crear bloque de horario flexible en horarios_especialistas
            int idHorario = 0;
            String sqlHor = "INSERT INTO horarios_especialistas (id_especialista, dia_semana, hora_inicio, hora_fin, disponible) VALUES (?,?,?,?,0)";
            try (PreparedStatement ps = con.prepareStatement(sqlHor, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, idEspecialista);
                ps.setString(2, diaSemana);
                ps.setTime(3, Time.valueOf(horaInicio));
                ps.setTime(4, Time.valueOf(horaFin));
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) idHorario = rs.getInt(1);
                }
            }

            // 3. Insertar Matricula
            String sqlMat = "INSERT INTO matriculas (id_paciente, id_especialista, id_plan, id_horario, fecha_inicio, sesiones_restantes, monto_mensual) "
                    + "SELECT ?, ?, id_plan, ?, GETDATE(), sesiones_mes, precio_lempiras FROM planes WHERE id_plan = ? AND activo = 1";
            try (PreparedStatement ps = con.prepareStatement(sqlMat)) {
                ps.setInt(1, idPaciente);
                ps.setInt(2, idEspecialista);
                ps.setInt(3, idHorario);
                ps.setInt(4, idPlan);
                ps.executeUpdate();
            }

            con.commit();
            req.setAttribute("mensaje", "Paciente matriculado exitosamente con horario " + diaSemana + " de " + horaInicioStr + " a " + horaFinStr + ".");
            if (advertenciaCruce != null) {
                req.setAttribute("advertencia", advertenciaCruce);
            }
        } catch (Exception e) {
            req.setAttribute("error", "Error en matricula: " + e.getMessage());
        }
        cargarCatalogos(req);
        req.getRequestDispatcher("/WEB-INF/views/matriculas.jsp").forward(req, resp);
    }
}
