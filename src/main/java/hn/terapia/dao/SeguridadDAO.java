package hn.terapia.dao;

import hn.terapia.config.DBConnection;
import hn.terapia.model.ConfiguracionSeguridad;
import java.sql.*;

public class SeguridadDAO {

    public ConfiguracionSeguridad obtenerConfiguracion() throws SQLException {
        String sql = "SELECT * FROM configuracion_seguridad WHERE id_config = 1";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            ConfiguracionSeguridad cfg = new ConfiguracionSeguridad();
            if (rs.next()) {
                cfg.setMaxIntentosFallidos(rs.getInt("max_intentos_fallidos"));
                cfg.setMinutosBloqueo(rs.getInt("minutos_bloqueo"));
                cfg.setMinLongitudPassword(rs.getInt("min_longitud_password"));
                cfg.setRequiereMayuscula(rs.getBoolean("requiere_mayuscula"));
                cfg.setRequiereMinuscula(rs.getBoolean("requiere_minuscula"));
                cfg.setRequiereNumero(rs.getBoolean("requiere_numero"));
                cfg.setRequiereEspecial(rs.getBoolean("requiere_especial"));
            }
            return cfg;
        }
    }

    public void actualizarConfiguracion(ConfiguracionSeguridad cfg) throws SQLException {
        String sql = "UPDATE configuracion_seguridad SET max_intentos_fallidos=?, minutos_bloqueo=?, "
                + "min_longitud_password=?, requiere_mayuscula=?, requiere_minuscula=?, "
                + "requiere_numero=?, requiere_especial=?, actualizado_en=SYSDATETIME() WHERE id_config=1";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cfg.getMaxIntentosFallidos());
            ps.setInt(2, cfg.getMinutosBloqueo());
            ps.setInt(3, cfg.getMinLongitudPassword());
            ps.setBoolean(4, cfg.isRequiereMayuscula());
            ps.setBoolean(5, cfg.isRequiereMinuscula());
            ps.setBoolean(6, cfg.isRequiereNumero());
            ps.setBoolean(7, cfg.isRequiereEspecial());
            ps.executeUpdate();
        }
    }
}
