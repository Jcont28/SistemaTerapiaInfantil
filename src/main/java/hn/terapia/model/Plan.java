package hn.terapia.model;

import java.math.BigDecimal;

public class Plan {
    private int idPlan;
    private String nombre;
    private int sesionesMes;
    private BigDecimal precioLempiras;
    private String descripcion;
    private boolean activo;

    public int getIdPlan() { return idPlan; }
    public void setIdPlan(int idPlan) { this.idPlan = idPlan; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public int getSesionesMes() { return sesionesMes; }
    public void setSesionesMes(int sesionesMes) { this.sesionesMes = sesionesMes; }
    public BigDecimal getPrecioLempiras() { return precioLempiras; }
    public void setPrecioLempiras(BigDecimal precioLempiras) { this.precioLempiras = precioLempiras; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
