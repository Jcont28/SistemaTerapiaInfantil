package hn.terapia.security;

import hn.terapia.model.Usuario;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@WebFilter({"/dashboard", "/usuarios", "/matriculas", "/planes", "/actividades", "/reportes", "/facturacion", "/calendario", "/seguridad"})
public class AuthFilter implements Filter {

    private static final Map<String, String> RUTA_PERMISO = new HashMap<>();

    static {
        RUTA_PERMISO.put("/usuarios", "GESTIONAR_USUARIOS");
        RUTA_PERMISO.put("/seguridad", "CONFIGURAR_SEGURIDAD");
        RUTA_PERMISO.put("/matriculas", "MATRICULAR_PACIENTES");
        RUTA_PERMISO.put("/planes", "GESTIONAR_PLANES");
        RUTA_PERMISO.put("/actividades", "REGISTRAR_ACTIVIDADES");
        RUTA_PERMISO.put("/reportes", "VER_REPORTES");
        RUTA_PERMISO.put("/facturacion", "GESTIONAR_FACTURACION");
        RUTA_PERMISO.put("/calendario", "GESTIONAR_CALENDARIO");
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        HttpSession session = req.getSession(false);

        if (session == null || session.getAttribute("usuarioLogueado") == null) {
            res.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        Usuario usuario = (Usuario) session.getAttribute("usuarioLogueado");
        String path = req.getServletPath();
        String permisoRequerido = RUTA_PERMISO.get(path);

        if (permisoRequerido != null) {
            boolean esAdmin = "ADMIN".equalsIgnoreCase(usuario.getNombreRol());
            boolean tienePermiso = usuario.tienePermiso(permisoRequerido);

            // Compatibilidad si la BD aun no tiene el permiso GESTIONAR_FACTURACION insertado: RECEPCION tiene MATRICULAR_PACIENTES
            if (!tienePermiso && "GESTIONAR_FACTURACION".equals(permisoRequerido)
                    && "RECEPCION".equalsIgnoreCase(usuario.getNombreRol())) {
                tienePermiso = true;
            }

            if (!esAdmin && !tienePermiso) {
                session.setAttribute("errorAcceso", "Acceso denegado: su rol (" + usuario.getNombreRol()
                        + ") no tiene permisos para acceder al modulo " + path + ".");
                res.sendRedirect(req.getContextPath() + "/dashboard");
                return;
            }
        }

        chain.doFilter(request, response);
    }
}
