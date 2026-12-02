package hn.terapia.servlet;

import hn.terapia.config.DBConnection;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@WebServlet("/dashboard")
public class DashboardServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int totalPacientes = 0;
        int totalEspecialistas = 0;
        int planesActivos = 0;
        List<Map<String, Object>> horasEspecialistas = new ArrayList<>();
        Map<String, Object> proximoEvento = null;

        try (Connection con = DBConnection.getConnection()) {
            // 1. Total pacientes registrados
            try (PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM pacientes");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) totalPacientes = rs.getInt(1);
            }

            // 2. Total especialistas registrados
            String sqlEspCount = "SELECT COUNT(*) FROM usuarios u INNER JOIN roles r ON u.id_rol = r.id_rol "
                    + "WHERE r.nombre IN ('PSICOLOGO', 'PEDAGOGO') OR (u.especialidad IS NOT NULL AND LTRIM(RTRIM(u.especialidad)) <> '')";
            try (PreparedStatement ps = con.prepareStatement(sqlEspCount);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) totalEspecialistas = rs.getInt(1);
            }

            // 3. Total planes activos
            try (PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM planes WHERE activo = 1");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) planesActivos = rs.getInt(1);
            }

            // 4. Horas cubiertas por cada especialista (horarios ocupados / asignados)
            String sqlHoras = "SELECT u.nombre_completo, ISNULL(u.especialidad, r.nombre) AS especialidad, u.activo, "
                    + "COUNT(CASE WHEN h.disponible = 0 THEN 1 END) AS bloques_ocupados, "
                    + "COUNT(h.id_horario) AS bloques_totales, "
                    + "ISNULL(SUM(CASE WHEN h.disponible = 0 THEN DATEDIFF(MINUTE, h.hora_inicio, h.hora_fin) ELSE 0 END), 0) / 60.0 AS horas_cubiertas "
                    + "FROM usuarios u "
                    + "INNER JOIN roles r ON u.id_rol = r.id_rol "
                    + "LEFT JOIN horarios_especialistas h ON u.id_usuario = h.id_especialista "
                    + "WHERE r.nombre IN ('PSICOLOGO', 'PEDAGOGO') OR (u.especialidad IS NOT NULL AND LTRIM(RTRIM(u.especialidad)) <> '') "
                    + "GROUP BY u.id_usuario, u.nombre_completo, u.especialidad, r.nombre, u.activo "
                    + "ORDER BY horas_cubiertas DESC, u.nombre_completo ASC";
            try (PreparedStatement ps = con.prepareStatement(sqlHoras);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> fila = new HashMap<>();
                    fila.put("nombre", rs.getString("nombre_completo"));
                    fila.put("especialidad", rs.getString("especialidad"));
                    fila.put("activo", rs.getBoolean("activo"));
                    fila.put("bloquesOcupados", rs.getInt("bloques_ocupados"));
                    fila.put("bloquesTotales", rs.getInt("bloques_totales"));
                    fila.put("horasCubiertas", String.format(Locale.US, "%.1f", rs.getDouble("horas_cubiertas")));
                    horasEspecialistas.add(fila);
                }
            }

            // 5. Proxima fecha en calendario (reserva o celebracion)
            String sqlEvento = "SELECT TOP 1 titulo, tipo_evento, fecha_inicio, descripcion, color_hex "
                    + "FROM eventos_calendario WHERE fecha_inicio >= SYSDATETIME() ORDER BY fecha_inicio ASC";
            try (PreparedStatement ps = con.prepareStatement(sqlEvento);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    proximoEvento = new HashMap<>();
                    proximoEvento.put("titulo", rs.getString("titulo"));
                    proximoEvento.put("tipo", rs.getString("tipo_evento"));
                    Timestamp ts = rs.getTimestamp("fecha_inicio");
                    proximoEvento.put("fecha", ts != null ? ts.toLocalDateTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) : "");
                    proximoEvento.put("descripcion", rs.getString("descripcion"));
                    proximoEvento.put("color", rs.getString("color_hex"));
                }
            }
        } catch (Exception e) {
            req.setAttribute("errorDashboard", "No se pudieron cargar algunas metricas: " + e.getMessage());
        }

        req.setAttribute("totalPacientes", totalPacientes);
        req.setAttribute("totalEspecialistas", totalEspecialistas);
        req.setAttribute("planesActivos", planesActivos);
        req.setAttribute("horasEspecialistas", horasEspecialistas);
        req.setAttribute("proximoEvento", proximoEvento);
        req.getRequestDispatcher("/WEB-INF/views/dashboard.jsp").forward(req, resp);
    }
}
