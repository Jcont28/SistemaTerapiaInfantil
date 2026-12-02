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

@WebServlet("/usuarios")
public class UsuariosServlet extends HttpServlet {
    private final UsuarioDAO usuarioDAO = new UsuarioDAO();
    private final SeguridadDAO seguridadDAO = new SeguridadDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            req.setAttribute("usuarios", usuarioDAO.listarTodos());
            req.setAttribute("config", seguridadDAO.obtenerConfiguracion());
        } catch (Exception e) {
            req.setAttribute("error", "Error cargando usuarios: " + e.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/views/usuarios.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String accion = req.getParameter("accion");
        try {
            if ("toggleEstado".equals(accion)) {
                int idUsuario = Integer.parseInt(req.getParameter("idUsuario"));
                boolean nuevoEstado = Boolean.parseBoolean(req.getParameter("nuevoEstado"));
                Usuario logueado = (Usuario) req.getSession().getAttribute("usuarioLogueado");
                if (logueado != null && logueado.getIdUsuario() == idUsuario && !nuevoEstado) {
                    req.setAttribute("error", "No puede desactivar su propia cuenta mientras esta en sesion.");
                } else {
                    usuarioDAO.cambiarEstado(idUsuario, nuevoEstado);
                    req.setAttribute("mensaje", nuevoEstado
                            ? "Usuario activado correctamente."
                            : "Usuario desactivado correctamente (el historial se conserva).");
                }
            } else if ("editar".equals(accion)) {
                ConfiguracionSeguridad cfg = seguridadDAO.obtenerConfiguracion();
                String nuevaPassword = req.getParameter("password");
                boolean cambiarPass = nuevaPassword != null && !nuevaPassword.isBlank();

                if (cambiarPass) {
                    String errorPass = PasswordValidator.validate(nuevaPassword, cfg.getMinLongitudPassword(),
                            cfg.isRequiereMayuscula(), cfg.isRequiereMinuscula(),
                            cfg.isRequiereNumero(), cfg.isRequiereEspecial());
                    if (errorPass != null) {
                        req.setAttribute("error", "Politica de Hardening al editar contraseña: " + errorPass);
                        doGet(req, resp);
                        return;
                    }
                }

                Usuario u = new Usuario();
                u.setIdUsuario(Integer.parseInt(req.getParameter("idUsuario")));
                u.setNombreCompleto(req.getParameter("nombreCompleto"));
                u.setEmail(req.getParameter("email"));
                u.setIdRol(Integer.parseInt(req.getParameter("idRol")));
                u.setEspecialidad(req.getParameter("especialidad"));
                if (cambiarPass) {
                    u.setPasswordHash(PasswordValidator.hash(nuevaPassword));
                }

                usuarioDAO.actualizarUsuario(u, cambiarPass);
                req.setAttribute("mensaje", cambiarPass
                        ? "Usuario y contraseña actualizados exitosamente."
                        : "Datos del usuario actualizados exitosamente.");
            } else {
                ConfiguracionSeguridad cfg = seguridadDAO.obtenerConfiguracion();
                String password = req.getParameter("password");
                String errorPass = PasswordValidator.validate(password, cfg.getMinLongitudPassword(),
                        cfg.isRequiereMayuscula(), cfg.isRequiereMinuscula(),
                        cfg.isRequiereNumero(), cfg.isRequiereEspecial());

                if (errorPass != null) {
                    req.setAttribute("error", "Politica de Hardening: " + errorPass);
                    doGet(req, resp);
                    return;
                }

                Usuario u = new Usuario();
                u.setNombreCompleto(req.getParameter("nombreCompleto"));
                u.setUsername(req.getParameter("username"));
                u.setEmail(req.getParameter("email"));
                u.setPasswordHash(PasswordValidator.hash(password));
                u.setIdRol(Integer.parseInt(req.getParameter("idRol")));
                u.setEspecialidad(req.getParameter("especialidad"));

                usuarioDAO.crearUsuario(u);
                req.setAttribute("mensaje", "Usuario creado exitosamente con contraseña cifrada (BCrypt).");
            }
        } catch (Exception e) {
            req.setAttribute("error", "Error procesando usuario: " + e.getMessage());
        }
        doGet(req, resp);
    }
}
