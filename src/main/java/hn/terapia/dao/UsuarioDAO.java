package hn.terapia.dao;

import hn.terapia.config.DBConnection;
import hn.terapia.model.Usuario;
import java.sql.*;
import java.util.*;

public class UsuarioDAO {

    public Usuario buscarPorUsername(String username) throws SQLException {
        String sql = "SELECT u.*, r.nombre AS nombre_rol FROM usuarios u "
                + "INNER JOIN roles r ON u.id_rol = r.id_rol WHERE u.username = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Usuario u = mapRow(rs);
                    u.setPermisos(obtenerPermisosPorRol(con, u.getIdRol()));
                    return u;
                }
            }
        }
        return null;
    }

    private Set<String> obtenerPermisosPorRol(Connection con, int idRol) throws SQLException {
        Set<String> permisos = new HashSet<>();
        String sql = "SELECT p.codigo FROM permisos p INNER JOIN rol_permisos rp ON p.id_permiso = rp.id_permiso WHERE rp.id_rol = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, idRol);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) permisos.add(rs.getString("codigo"));
            }
        }
        return permisos;
    }

    public void registrarIntentoFallido(int idUsuario, int maxIntentos, int minutosBloqueo) throws SQLException {
        String sql = "UPDATE usuarios SET intentos_fallidos = intentos_fallidos + 1, "
                + "bloqueado_hasta = CASE WHEN intentos_fallidos + 1 >= ? "
                + "THEN DATEADD(MINUTE, ?, SYSDATETIME()) ELSE bloqueado_hasta END "
                + "WHERE id_usuario = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, maxIntentos);
            ps.setInt(2, minutosBloqueo);
            ps.setInt(3, idUsuario);
            ps.executeUpdate();
        }
    }

    public void resetearIntentos(int idUsuario) throws SQLException {
        String sql = "UPDATE usuarios SET intentos_fallidos = 0, bloqueado_hasta = NULL, ultimo_acceso = SYSDATETIME() WHERE id_usuario = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            ps.executeUpdate();
        }
    }

    public List<Usuario> listarTodos() throws SQLException {
        List<Usuario> lista = new ArrayList<>();
        String sql = "SELECT u.*, r.nombre AS nombre_rol FROM usuarios u INNER JOIN roles r ON u.id_rol = r.id_rol ORDER BY u.id_usuario DESC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapRow(rs));
        }
        return lista;
    }

    public List<Usuario> listarEspecialistasActivos() throws SQLException {
        List<Usuario> lista = new ArrayList<>();
        String sql = "SELECT u.*, r.nombre AS nombre_rol FROM usuarios u "
                + "INNER JOIN roles r ON u.id_rol = r.id_rol "
                + "WHERE u.activo = 1 AND (r.nombre IN ('PSICOLOGO', 'PEDAGOGO') OR (u.especialidad IS NOT NULL AND LTRIM(RTRIM(u.especialidad)) <> '')) "
                + "ORDER BY u.nombre_completo ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapRow(rs));
        }
        return lista;
    }

    public void crearUsuario(Usuario u) throws SQLException {
        String sql = "INSERT INTO usuarios (nombre_completo, username, email, password_hash, id_rol, especialidad, activo) VALUES (?,?,?,?,?,?,1)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.getNombreCompleto());
            ps.setString(2, u.getUsername());
            ps.setString(3, u.getEmail());
            ps.setString(4, u.getPasswordHash());
            ps.setInt(5, u.getIdRol());
            String esp = (u.getEspecialidad() == null || u.getEspecialidad().isBlank()) ? null : u.getEspecialidad();
            ps.setString(6, esp);
            ps.executeUpdate();
        }
    }

    public void actualizarUsuario(Usuario u, boolean actualizarPassword) throws SQLException {
        String sql = actualizarPassword
                ? "UPDATE usuarios SET nombre_completo=?, email=?, id_rol=?, especialidad=?, password_hash=? WHERE id_usuario=?"
                : "UPDATE usuarios SET nombre_completo=?, email=?, id_rol=?, especialidad=? WHERE id_usuario=?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.getNombreCompleto());
            ps.setString(2, u.getEmail());
            ps.setInt(3, u.getIdRol());
            String esp = (u.getEspecialidad() == null || u.getEspecialidad().isBlank()) ? null : u.getEspecialidad();
            ps.setString(4, esp);
            if (actualizarPassword) {
                ps.setString(5, u.getPasswordHash());
                ps.setInt(6, u.getIdUsuario());
            } else {
                ps.setInt(5, u.getIdUsuario());
            }
            ps.executeUpdate();
        }
    }

    public void cambiarEstado(int idUsuario, boolean activo) throws SQLException {
        String sql = "UPDATE usuarios SET activo = ? WHERE id_usuario = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setInt(2, idUsuario);
            ps.executeUpdate();
        }
    }

    private Usuario mapRow(ResultSet rs) throws SQLException {
        Usuario u = new Usuario();
        u.setIdUsuario(rs.getInt("id_usuario"));
        u.setNombreCompleto(rs.getString("nombre_completo"));
        u.setUsername(rs.getString("username"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setIdRol(rs.getInt("id_rol"));
        u.setNombreRol(rs.getString("nombre_rol"));
        u.setEspecialidad(rs.getString("especialidad"));
        u.setActivo(rs.getBoolean("activo"));
        u.setIntentosFallidos(rs.getInt("intentos_fallidos"));
        Timestamp ts = rs.getTimestamp("bloqueado_hasta");
        if (ts != null) u.setBloqueadoHasta(ts.toLocalDateTime());
        return u;
    }
}
