package hn.terapia.servlet;

import hn.terapia.dao.SeguridadDAO;
import hn.terapia.model.ConfiguracionSeguridad;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/seguridad")
public class SeguridadServlet extends HttpServlet {
    private final SeguridadDAO seguridadDAO = new SeguridadDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            req.setAttribute("config", seguridadDAO.obtenerConfiguracion());
        } catch (Exception e) {
            req.setAttribute("error", e.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/views/seguridad.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            ConfiguracionSeguridad cfg = new ConfiguracionSeguridad();
            cfg.setMaxIntentosFallidos(Integer.parseInt(req.getParameter("maxIntentos")));
            cfg.setMinutosBloqueo(Integer.parseInt(req.getParameter("minutosBloqueo")));
            cfg.setMinLongitudPassword(Integer.parseInt(req.getParameter("minLongitud")));
            cfg.setRequiereMayuscula(req.getParameter("reqUpper") != null);
            cfg.setRequiereMinuscula(req.getParameter("reqLower") != null);
            cfg.setRequiereNumero(req.getParameter("reqDigit") != null);
            cfg.setRequiereEspecial(req.getParameter("reqSpecial") != null);

            seguridadDAO.actualizarConfiguracion(cfg);
            req.setAttribute("mensaje", "Politicas de autobloqueo y hardening actualizadas correctamente.");
        } catch (Exception e) {
            req.setAttribute("error", "Error actualizando seguridad: " + e.getMessage());
        }
        doGet(req, resp);
    }
}
