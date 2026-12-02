package hn.terapia.servlet;

import com.google.gson.Gson;
import hn.terapia.config.DBConnection;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import java.util.*;

@WebServlet("/calendario")
public class CalendarioServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if ("json".equals(req.getParameter("format"))) {
            resp.setContentType("application/json;charset=UTF-8");
            List<Map<String, Object>> eventos = new ArrayList<>();
            String sql = "SELECT id_evento, titulo, tipo_evento, fecha_inicio, fecha_fin, color_hex, descripcion FROM eventos_calendario";
            try (Connection con = DBConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> ev = new HashMap<>();
                    ev.put("id", rs.getInt("id_evento"));
                    ev.put("title", rs.getString("titulo"));
                    ev.put("start", rs.getTimestamp("fecha_inicio").toLocalDateTime().toString());
                    ev.put("end", rs.getTimestamp("fecha_fin").toLocalDateTime().toString());
                    ev.put("color", rs.getString("color_hex"));
                    ev.put("description", rs.getString("descripcion"));
                    eventos.add(ev);
                }
            } catch (Exception ignored) {}
            resp.getWriter().write(new Gson().toJson(eventos));
            return;
        }
        req.getRequestDispatcher("/WEB-INF/views/calendario.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String sql = "INSERT INTO eventos_calendario (titulo, tipo_evento, fecha_inicio, fecha_fin, color_hex, descripcion) VALUES (?,?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, req.getParameter("titulo"));
            ps.setString(2, req.getParameter("tipoEvento"));
            ps.setString(3, req.getParameter("fechaInicio"));
            ps.setString(4, req.getParameter("fechaFin"));
            ps.setString(5, req.getParameter("colorHex"));
            ps.setString(6, req.getParameter("descripcion"));
            ps.executeUpdate();
            req.setAttribute("mensaje", "Evento agregado al calendario.");
        } catch (Exception e) {
            req.setAttribute("error", "Error al guardar evento: " + e.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/views/calendario.jsp").forward(req, resp);
    }
}
