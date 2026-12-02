package hn.terapia.servlet;

import hn.terapia.dao.SeguridadDAO;
import hn.terapia.dao.UsuarioDAO;
import hn.terapia.model.ConfiguracionSeguridad;
import hn.terapia.model.Usuario;
import hn.terapia.security.PasswordValidator;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final SeguridadDAO seguridadDAO = new SeguridadDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String username = req.getParameter("username");
        String password = req.getParameter("password_hash");

        try {
            ConfiguracionSeguridad cfg = seguridadDAO.obtenerConfiguracion();
            Usuario usuario = usuarioDAO.buscarPorUsername(username);

            if (usuario == null || !usuario.isActivo()) {
                req.setAttribute("error", "Credenciales invalidas o cuenta inactiva.");
                req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
                return;
            }

            // Verificar autobloqueo
            if (usuario.getBloqueadoHasta() != null && usuario.getBloqueadoHasta().isAfter(LocalDateTime.now())) {
                long minutosRestantes = Duration.between(LocalDateTime.now(), usuario.getBloqueadoHasta()).toMinutes() + 1;
                req.setAttribute("error", "Cuenta bloqueada temporalmente por intentos fallidos. Intente nuevamente en " + minutosRestantes + " minuto(s).");
                req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
                return;
            }

            if (PasswordValidator.verify(password, usuario.getPasswordHash())) {
                usuarioDAO.resetearIntentos(usuario.getIdUsuario());
                HttpSession session = req.getSession(true);
                session.setAttribute("usuarioLogueado", usuario);
                session.setMaxInactiveInterval(30 * 60); // 30 minutos
                resp.sendRedirect(req.getContextPath() + "/dashboard");
            } else {
                usuarioDAO.registrarIntentoFallido(usuario.getIdUsuario(), cfg.getMaxIntentosFallidos(), cfg.getMinutosBloqueo());
                int restantes = cfg.getMaxIntentosFallidos() - (usuario.getIntentosFallidos() + 1);
                if (restantes <= 0) {
                    req.setAttribute("error", "Ha excedido el maximo de intentos. Cuenta bloqueada por " + cfg.getMinutosBloqueo() + " minutos.");
                } else {
                    req.setAttribute("error", "Contraseña incorrecta. Le quedan " + restantes + " intento(s) antes del autobloqueo.");
                }
                req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
            }
        } catch (Exception e) {
            req.setAttribute("error", "Error de conexion con Azure SQL Server: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req, resp);
        }
    }
}
