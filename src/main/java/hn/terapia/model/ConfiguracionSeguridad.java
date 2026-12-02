package hn.terapia.model;

public class ConfiguracionSeguridad {
    private int maxIntentosFallidos = 3;
    private int minutosBloqueo = 15;
    private int minLongitudPassword = 12;
    private boolean requiereMayuscula = true;
    private boolean requiereMinuscula = true;
    private boolean requiereNumero = true;
    private boolean requiereEspecial = true;

    public int getMaxIntentosFallidos() { return maxIntentosFallidos; }
    public void setMaxIntentosFallidos(int maxIntentosFallidos) { this.maxIntentosFallidos = maxIntentosFallidos; }
    public int getMinutosBloqueo() { return minutosBloqueo; }
    public void setMinutosBloqueo(int minutosBloqueo) { this.minutosBloqueo = minutosBloqueo; }
    public int getMinLongitudPassword() { return minLongitudPassword; }
    public void setMinLongitudPassword(int minLongitudPassword) { this.minLongitudPassword = minLongitudPassword; }
    public boolean isRequiereMayuscula() { return requiereMayuscula; }
    public void setRequiereMayuscula(boolean requiereMayuscula) { this.requiereMayuscula = requiereMayuscula; }
    public boolean isRequiereMinuscula() { return requiereMinuscula; }
    public void setRequiereMinuscula(boolean requiereMinuscula) { this.requiereMinuscula = requiereMinuscula; }
    public boolean isRequiereNumero() { return requiereNumero; }
    public void setRequiereNumero(boolean requiereNumero) { this.requiereNumero = requiereNumero; }
    public boolean isRequiereEspecial() { return requiereEspecial; }
    public void setRequiereEspecial(boolean requiereEspecial) { this.requiereEspecial = requiereEspecial; }
}
