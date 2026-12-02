package hn.terapia.servlet;

import hn.terapia.dao.PlanDAO;
import hn.terapia.model.Plan;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigDecimal;

@WebServlet("/planes")
public class PlanesServlet extends HttpServlet {
    private final PlanDAO planDAO = new PlanDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            req.setAttribute("planes", planDAO.listarTodos());
        } catch (Exception e) {
            req.setAttribute("error", "Error cargando planes: " + e.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/views/planes.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String accion = req.getParameter("accion");
        try {
            if ("toggleEstado".equals(accion)) {
                int idPlan = Integer.parseInt(req.getParameter("idPlan"));
                boolean nuevoEstado = Boolean.parseBoolean(req.getParameter("nuevoEstado"));
                planDAO.cambiarEstado(idPlan, nuevoEstado);
                req.setAttribute("mensaje", nuevoEstado
                        ? "Plan marcado como ACTIVO. Ahora esta disponible en Matriculas."
                        : "Plan marcado como INACTIVO. Ya no aparecera en nuevas matriculas (historial conservado).");
            } else {
                Plan p = new Plan();
                p.setNombre(req.getParameter("nombre"));
                p.setSesionesMes(Integer.parseInt(req.getParameter("sesionesMes")));
                p.setPrecioLempiras(new BigDecimal(req.getParameter("precioLempiras")));
                p.setDescripcion(req.getParameter("descripcion"));
                planDAO.crearPlan(p);
                req.setAttribute("mensaje", "Plan creado exitosamente en estado ACTIVO.");
            }
        } catch (Exception e) {
            req.setAttribute("error", "Error procesando plan: " + e.getMessage());
        }
        doGet(req, resp);
    }
}
