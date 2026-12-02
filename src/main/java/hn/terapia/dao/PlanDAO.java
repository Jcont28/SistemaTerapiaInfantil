package hn.terapia.dao;

import hn.terapia.config.DBConnection;
import hn.terapia.model.Plan;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PlanDAO {

    public List<Plan> listarTodos() throws SQLException {
        List<Plan> lista = new ArrayList<>();
        String sql = "SELECT * FROM planes ORDER BY activo DESC, precio_lempiras ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapRow(rs));
            }
        }
        return lista;
    }

    public List<Plan> listarActivos() throws SQLException {
        List<Plan> lista = new ArrayList<>();
        String sql = "SELECT * FROM planes WHERE activo = 1 ORDER BY precio_lempiras ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapRow(rs));
            }
        }
        return lista;
    }

    public void crearPlan(Plan p) throws SQLException {
        String sql = "INSERT INTO planes (nombre, sesiones_mes, precio_lempiras, descripcion, activo) VALUES (?,?,?,?,1)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getNombre());
            ps.setInt(2, p.getSesionesMes());
            ps.setBigDecimal(3, p.getPrecioLempiras());
            ps.setString(4, p.getDescripcion());
            ps.executeUpdate();
        }
    }

    public void cambiarEstado(int idPlan, boolean activo) throws SQLException {
        String sql = "UPDATE planes SET activo = ? WHERE id_plan = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setInt(2, idPlan);
            ps.executeUpdate();
        }
    }

    private Plan mapRow(ResultSet rs) throws SQLException {
        Plan p = new Plan();
        p.setIdPlan(rs.getInt("id_plan"));
        p.setNombre(rs.getString("nombre"));
        p.setSesionesMes(rs.getInt("sesiones_mes"));
        p.setPrecioLempiras(rs.getBigDecimal("precio_lempiras"));
        p.setDescripcion(rs.getString("descripcion"));
        p.setActivo(rs.getBoolean("activo"));
        return p;
    }
}
