package hn.terapia.servlet;

import hn.terapia.config.DBConnection;
import hn.terapia.model.Usuario;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

@WebServlet("/facturacion")
public class FacturacionServlet extends HttpServlet {

    private void garantizarTablas(Connection con) throws SQLException {
        String ddlFacturas = "IF OBJECT_ID('facturas', 'U') IS NULL BEGIN "
                + "CREATE TABLE facturas ("
                + "id_factura INT IDENTITY(1,1) PRIMARY KEY, "
                + "numero_factura NVARCHAR(30) NOT NULL UNIQUE, "
                + "id_matricula INT NOT NULL, "
                + "id_paciente INT NOT NULL, "
                + "periodo_mes INT NOT NULL, "
                + "periodo_anio INT NOT NULL, "
                + "sesiones_plan INT NOT NULL, "
                + "sesiones_realizadas INT NOT NULL DEFAULT 0, "
                + "subtotal_lempiras DECIMAL(10,2) NOT NULL, "
                + "descuento_lempiras DECIMAL(10,2) NOT NULL DEFAULT 0, "
                + "total_lempiras DECIMAL(10,2) NOT NULL, "
                + "monto_pagado DECIMAL(10,2) NOT NULL DEFAULT 0, "
                + "estado NVARCHAR(25) NOT NULL DEFAULT 'PENDIENTE', "
                + "observaciones NVARCHAR(300) NULL, "
                + "fecha_emision DATETIME2 NOT NULL DEFAULT SYSDATETIME(), "
                + "CONSTRAINT FK_Fact_Matricula FOREIGN KEY (id_matricula) REFERENCES matriculas(id_matricula), "
                + "CONSTRAINT FK_Fact_Paciente FOREIGN KEY (id_paciente) REFERENCES pacientes(id_paciente)"
                + "); END";

        String ddlFactEval = "IF OBJECT_ID('factura_evaluaciones', 'U') IS NULL BEGIN "
                + "CREATE TABLE factura_evaluaciones ("
                + "id_factura_eval INT IDENTITY(1,1) PRIMARY KEY, "
                + "id_factura INT NOT NULL, "
                + "id_registro INT NOT NULL, "
                + "fecha_actividad DATE NOT NULL, "
                + "actividad_nombre NVARCHAR(150) NOT NULL, "
                + "categoria NVARCHAR(80) NOT NULL, "
                + "especialista_nombre NVARCHAR(120) NOT NULL, "
                + "nivel_avance NVARCHAR(40) NOT NULL, "
                + "observaciones NVARCHAR(500) NULL, "
                + "CONSTRAINT FK_FactEval_Factura FOREIGN KEY (id_factura) REFERENCES facturas(id_factura) ON DELETE CASCADE, "
                + "CONSTRAINT FK_FactEval_Registro FOREIGN KEY (id_registro) REFERENCES registro_actividades(id_registro)"
                + "); END";

        String ddlPagos = "IF OBJECT_ID('pagos_factura', 'U') IS NULL BEGIN "
                + "CREATE TABLE pagos_factura ("
                + "id_pago INT IDENTITY(1,1) PRIMARY KEY, "
                + "id_factura INT NOT NULL, "
                + "monto_pagado DECIMAL(10,2) NOT NULL, "
                + "metodo_pago NVARCHAR(40) NOT NULL, "
                + "referencia_pago NVARCHAR(80) NULL, "
                + "recibido_por NVARCHAR(120) NULL, "
                + "fecha_pago DATETIME2 NOT NULL DEFAULT SYSDATETIME(), "
                + "CONSTRAINT FK_Pago_Factura FOREIGN KEY (id_factura) REFERENCES facturas(id_factura)"
                + "); END";
        try (Statement st = con.createStatement()) {
            st.execute(ddlFacturas);
            st.execute(ddlFactEval);
            st.execute(ddlPagos);
        }
    }

    private void cargarDatos(HttpServletRequest req) {
        LocalDate hoy = LocalDate.now();
        int mes = hoy.getMonthValue();
        int anio = hoy.getYear();
        int idPacientePre = 0;

        try {
            if (req.getParameter("mes") != null && !req.getParameter("mes").isBlank()) {
                mes = Integer.parseInt(req.getParameter("mes"));
            }
            if (req.getParameter("anio") != null && !req.getParameter("anio").isBlank()) {
                anio = Integer.parseInt(req.getParameter("anio"));
            }
            if (req.getParameter("idPaciente") != null && !req.getParameter("idPaciente").isBlank()) {
                idPacientePre = Integer.parseInt(req.getParameter("idPaciente"));
            }
        } catch (NumberFormatException ignored) {}

        req.setAttribute("mesActual", mes);
        req.setAttribute("anioActual", anio);
        req.setAttribute("idPacientePre", idPacientePre);

        List<Map<String, Object>> matriculasFacturables = new ArrayList<>();
        List<Map<String, Object>> evaluacionesImportables = new ArrayList<>();
        List<Map<String, Object>> facturas = new ArrayList<>();
        List<Map<String, Object>> pagosRecientes = new ArrayList<>();
        Map<String, Object> facturaDetalle = null;
        List<Map<String, Object>> evaluacionesFacturaDetalle = new ArrayList<>();

        try (Connection con = DBConnection.getConnection()) {
            garantizarTablas(con);

            // Matriculas activas
            String sqlMat = "SELECT m.id_matricula, m.id_paciente, p.nombre_completo AS paciente, "
                    + "p.nombre_encargado, p.telefono_encargado, pl.nombre AS plan_nombre, "
                    + "pl.sesiones_mes, m.monto_mensual, u.nombre_completo AS especialista, "
                    + "(SELECT COUNT(*) FROM registro_actividades r "
                    + " WHERE r.id_paciente = m.id_paciente AND MONTH(r.fecha_actividad) = ? AND YEAR(r.fecha_actividad) = ?) AS sesiones_reportadas "
                    + "FROM matriculas m "
                    + "INNER JOIN pacientes p ON m.id_paciente = p.id_paciente "
                    + "INNER JOIN planes pl ON m.id_plan = pl.id_plan "
                    + "INNER JOIN usuarios u ON m.id_especialista = u.id_usuario "
                    + "WHERE m.estado = 'ACTIVA' "
                    + "ORDER BY p.nombre_completo ASC";
            try (PreparedStatement ps = con.prepareStatement(sqlMat)) {
                ps.setInt(1, mes);
                ps.setInt(2, anio);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> m = new HashMap<>();
                        m.put("idMatricula", rs.getInt("id_matricula"));
                        m.put("idPaciente", rs.getInt("id_paciente"));
                        m.put("paciente", rs.getString("paciente"));
                        m.put("encargado", rs.getString("nombre_encargado"));
                        m.put("telefono", rs.getString("telefono_encargado"));
                        m.put("plan", rs.getString("plan_nombre"));
                        m.put("sesionesPlan", rs.getInt("sesiones_mes"));
                        m.put("montoMensual", rs.getBigDecimal("monto_mensual"));
                        m.put("especialista", rs.getString("especialista"));
                        m.put("sesionesReportadas", rs.getInt("sesiones_reportadas"));
                        matriculasFacturables.add(m);
                    }
                }
            }

            // Cargar todas las evaluaciones hechas por los especialistas para poder importarlas en pantalla al elegir paciente/periodo
            String sqlEvalAll = "SELECT r.id_registro, r.id_paciente, r.fecha_actividad, "
                    + "MONTH(r.fecha_actividad) AS mes_act, YEAR(r.fecha_actividad) AS anio_act, "
                    + "c.nombre AS actividad, c.categoria, u.nombre_completo AS especialista, "
                    + "r.nivel_avance, ISNULL(r.observaciones, '') AS observaciones "
                    + "FROM registro_actividades r "
                    + "INNER JOIN catalogo_actividades c ON r.id_actividad = c.id_actividad "
                    + "INNER JOIN usuarios u ON r.id_especialista = u.id_usuario "
                    + "ORDER BY r.fecha_actividad DESC, r.id_registro DESC";
            try (PreparedStatement ps = con.prepareStatement(sqlEvalAll);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> ev = new HashMap<>();
                    ev.put("idRegistro", rs.getInt("id_registro"));
                    ev.put("idPaciente", rs.getInt("id_paciente"));
                    ev.put("fecha", rs.getDate("fecha_actividad").toString());
                    ev.put("mesAct", rs.getInt("mes_act"));
                    ev.put("anioAct", rs.getInt("anio_act"));
                    ev.put("actividad", rs.getString("actividad"));
                    ev.put("categoria", rs.getString("categoria"));
                    ev.put("especialista", rs.getString("especialista"));
                    ev.put("nivelAvance", rs.getString("nivel_avance"));
                    ev.put("observaciones", rs.getString("observaciones"));
                    evaluacionesImportables.add(ev);
                }
            }

            // Listado de facturas emitidas
            String sqlFact = "SELECT TOP 40 f.id_factura, f.numero_factura, f.periodo_mes, f.periodo_anio, "
                    + "f.sesiones_plan, f.sesiones_realizadas, f.subtotal_lempiras, f.descuento_lempiras, "
                    + "f.total_lempiras, f.monto_pagado, (f.total_lempiras - f.monto_pagado) AS saldo_pendiente, "
                    + "f.estado, f.observaciones, CONVERT(VARCHAR(16), f.fecha_emision, 120) AS fecha_emision, "
                    + "p.nombre_completo AS paciente, p.nombre_encargado, p.telefono_encargado, "
                    + "pl.nombre AS plan_nombre, u.nombre_completo AS especialista, "
                    + "(SELECT COUNT(*) FROM factura_evaluaciones fe WHERE fe.id_factura = f.id_factura) AS eval_adjuntas "
                    + "FROM facturas f "
                    + "INNER JOIN pacientes p ON f.id_paciente = p.id_paciente "
                    + "INNER JOIN matriculas m ON f.id_matricula = m.id_matricula "
                    + "INNER JOIN planes pl ON m.id_plan = pl.id_plan "
                    + "INNER JOIN usuarios u ON m.id_especialista = u.id_usuario "
                    + "ORDER BY f.id_factura DESC";
            try (PreparedStatement ps = con.prepareStatement(sqlFact);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> f = new HashMap<>();
                    f.put("idFactura", rs.getInt("id_factura"));
                    f.put("numeroFactura", rs.getString("numero_factura"));
                    f.put("periodoMes", rs.getInt("periodo_mes"));
                    f.put("periodoAnio", rs.getInt("periodo_anio"));
                    f.put("sesionesPlan", rs.getInt("sesiones_plan"));
                    f.put("sesionesRealizadas", rs.getInt("sesiones_realizadas"));
                    f.put("subtotal", rs.getBigDecimal("subtotal_lempiras"));
                    f.put("descuento", rs.getBigDecimal("descuento_lempiras"));
                    f.put("total", rs.getBigDecimal("total_lempiras"));
                    f.put("pagado", rs.getBigDecimal("monto_pagado"));
                    f.put("saldo", rs.getBigDecimal("saldo_pendiente"));
                    f.put("estado", rs.getString("estado"));
                    f.put("observaciones", rs.getString("observaciones"));
                    f.put("fechaEmision", rs.getString("fecha_emision"));
                    f.put("paciente", rs.getString("paciente"));
                    f.put("encargado", rs.getString("nombre_encargado"));
                    f.put("telefono", rs.getString("telefono_encargado"));
                    f.put("planNombre", rs.getString("plan_nombre"));
                    f.put("especialista", rs.getString("especialista"));
                    f.put("evalAdjuntas", rs.getInt("eval_adjuntas"));
                    facturas.add(f);
                }
            }

            // Si se solicita ver comprobante imprimible de una factura, cargar sus evaluaciones guardadas en BD
            if (req.getParameter("verFactura") != null) {
                int idVer = Integer.parseInt(req.getParameter("verFactura"));
                for (Map<String, Object> f : facturas) {
                    if ((int) f.get("idFactura") == idVer) {
                        facturaDetalle = f;
                        break;
                    }
                }
                if (facturaDetalle != null) {
                    String sqlFe = "SELECT fecha_actividad, actividad_nombre, categoria, especialista_nombre, nivel_avance, observaciones "
                            + "FROM factura_evaluaciones WHERE id_factura = ? ORDER BY fecha_actividad ASC, id_factura_eval ASC";
                    try (PreparedStatement ps = con.prepareStatement(sqlFe)) {
                        ps.setInt(1, idVer);
                        try (ResultSet rs = ps.executeQuery()) {
                            while (rs.next()) {
                                Map<String, Object> fe = new HashMap<>();
                                fe.put("fecha", rs.getDate("fecha_actividad").toString());
                                fe.put("actividad", rs.getString("actividad_nombre"));
                                fe.put("categoria", rs.getString("categoria"));
                                fe.put("especialista", rs.getString("especialista_nombre"));
                                fe.put("nivelAvance", rs.getString("nivel_avance"));
                                fe.put("observaciones", rs.getString("observaciones"));
                                evaluacionesFacturaDetalle.add(fe);
                            }
                        }
                    }
                }
            }

            // Historial de pagos recibidos
            String sqlPagos = "SELECT TOP 25 pg.id_pago, f.numero_factura, p.nombre_completo AS paciente, "
                    + "pg.monto_pagado, pg.metodo_pago, pg.referencia_pago, pg.recibido_por, "
                    + "CONVERT(VARCHAR(16), pg.fecha_pago, 120) AS fecha_pago "
                    + "FROM pagos_factura pg "
                    + "INNER JOIN facturas f ON pg.id_factura = f.id_factura "
                    + "INNER JOIN pacientes p ON f.id_paciente = p.id_paciente "
                    + "ORDER BY pg.id_pago DESC";
            try (PreparedStatement ps = con.prepareStatement(sqlPagos);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> pg = new HashMap<>();
                    pg.put("idPago", rs.getInt("id_pago"));
                    pg.put("numeroFactura", rs.getString("numero_factura"));
                    pg.put("paciente", rs.getString("paciente"));
                    pg.put("monto", rs.getBigDecimal("monto_pagado"));
                    pg.put("metodo", rs.getString("metodo_pago"));
                    pg.put("referencia", rs.getString("referencia_pago"));
                    pg.put("recibidoPor", rs.getString("recibido_por"));
                    pg.put("fechaPago", rs.getString("fecha_pago"));
                    pagosRecientes.add(pg);
                }
            }
        } catch (Exception e) {
            req.setAttribute("error", "Error cargando facturacion: " + e.getMessage());
        }

        req.setAttribute("matriculasFacturables", matriculasFacturables);
        req.setAttribute("evaluacionesImportables", evaluacionesImportables);
        req.setAttribute("facturas", facturas);
        req.setAttribute("pagosRecientes", pagosRecientes);
        req.setAttribute("facturaDetalle", facturaDetalle);
        req.setAttribute("evaluacionesFacturaDetalle", evaluacionesFacturaDetalle);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        cargarDatos(req);
        req.getRequestDispatcher("/WEB-INF/views/facturacion.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String accion = req.getParameter("accion");
        try (Connection con = DBConnection.getConnection()) {
            garantizarTablas(con);

            if ("generarFactura".equals(accion)) {
                int idMatricula = Integer.parseInt(req.getParameter("idMatricula"));
                int mes = Integer.parseInt(req.getParameter("periodoMes"));
                int anio = Integer.parseInt(req.getParameter("periodoAnio"));
                String modalidadCobro = req.getParameter("modalidadCobro");
                BigDecimal descuento = new BigDecimal(
                        (req.getParameter("descuento") == null || req.getParameter("descuento").isBlank())
                                ? "0" : req.getParameter("descuento"));
                String observaciones = req.getParameter("observaciones");
                String[] idsEvaluaciones = req.getParameterValues("idEvaluacion");

                String sqlInfo = "SELECT m.id_paciente, m.monto_mensual, pl.sesiones_mes, "
                        + "(SELECT COUNT(*) FROM registro_actividades r "
                        + " WHERE r.id_paciente = m.id_paciente AND MONTH(r.fecha_actividad) = ? AND YEAR(r.fecha_actividad) = ?) AS sesiones_reportadas "
                        + "FROM matriculas m INNER JOIN planes pl ON m.id_plan = pl.id_plan "
                        + "WHERE m.id_matricula = ?";
                int idPaciente = 0;
                int sesionesPlan = 0;
                int sesionesReportadas = 0;
                BigDecimal montoMensual = BigDecimal.ZERO;

                try (PreparedStatement ps = con.prepareStatement(sqlInfo)) {
                    ps.setInt(1, mes);
                    ps.setInt(2, anio);
                    ps.setInt(3, idMatricula);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            req.setAttribute("error", "No se encontro la matricula seleccionada.");
                            cargarDatos(req);
                            req.getRequestDispatcher("/WEB-INF/views/facturacion.jsp").forward(req, resp);
                            return;
                        }
                        idPaciente = rs.getInt("id_paciente");
                        sesionesPlan = rs.getInt("sesiones_mes");
                        sesionesReportadas = rs.getInt("sesiones_reportadas");
                        montoMensual = rs.getBigDecimal("monto_mensual");
                    }
                }

                // Si el usuario selecciono evaluaciones importadas, usar ese conteo como sesiones evaluadas en la factura
                int cantidadEvaluacionesAdjuntas = (idsEvaluaciones != null) ? idsEvaluaciones.length : 0;
                int sesionesParaCalculo = (cantidadEvaluacionesAdjuntas > 0) ? cantidadEvaluacionesAdjuntas : sesionesReportadas;

                BigDecimal subtotal = montoMensual;
                if ("PROPORCIONAL_SESIONES".equals(modalidadCobro) && sesionesPlan > 0) {
                    BigDecimal tarifaPorSesion = montoMensual.divide(BigDecimal.valueOf(sesionesPlan), 2, java.math.RoundingMode.HALF_UP);
                    subtotal = tarifaPorSesion.multiply(BigDecimal.valueOf(sesionesParaCalculo));
                }

                BigDecimal total = subtotal.subtract(descuento);
                if (total.compareTo(BigDecimal.ZERO) < 0) total = BigDecimal.ZERO;

                String numFactura = String.format("FAC-%d%02d-%04d", anio, mes, (int) (System.currentTimeMillis() % 10000));

                con.setAutoCommit(false);
                int idFacturaGenerada = 0;

                String sqlIns = "INSERT INTO facturas (numero_factura, id_matricula, id_paciente, periodo_mes, periodo_anio, "
                        + "sesiones_plan, sesiones_realizadas, subtotal_lempiras, descuento_lempiras, total_lempiras, monto_pagado, estado, observaciones) "
                        + "VALUES (?,?,?,?,?,?,?,?,?,?,0,'PENDIENTE',?)";
                try (PreparedStatement ps = con.prepareStatement(sqlIns, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, numFactura);
                    ps.setInt(2, idMatricula);
                    ps.setInt(3, idPaciente);
                    ps.setInt(4, mes);
                    ps.setInt(5, anio);
                    ps.setInt(6, sesionesPlan);
                    ps.setInt(7, sesionesParaCalculo);
                    ps.setBigDecimal(8, subtotal);
                    ps.setBigDecimal(9, descuento);
                    ps.setBigDecimal(10, total);
                    ps.setString(11, observaciones);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (rs.next()) idFacturaGenerada = rs.getInt(1);
                    }
                }

                // Guardar las evaluaciones importadas del especialista vinculadas a la factura en factura_evaluaciones
                if (idsEvaluaciones != null && idsEvaluaciones.length > 0 && idFacturaGenerada > 0) {
                    String sqlCopyEval = "INSERT INTO factura_evaluaciones (id_factura, id_registro, fecha_actividad, actividad_nombre, categoria, especialista_nombre, nivel_avance, observaciones) "
                            + "SELECT ?, r.id_registro, r.fecha_actividad, c.nombre, c.categoria, u.nombre_completo, r.nivel_avance, r.observaciones "
                            + "FROM registro_actividades r "
                            + "INNER JOIN catalogo_actividades c ON r.id_actividad = c.id_actividad "
                            + "INNER JOIN usuarios u ON r.id_especialista = u.id_usuario "
                            + "WHERE r.id_registro = ? AND r.id_paciente = ?";
                    try (PreparedStatement psEval = con.prepareStatement(sqlCopyEval)) {
                        for (String idRegStr : idsEvaluaciones) {
                            psEval.setInt(1, idFacturaGenerada);
                            psEval.setInt(2, Integer.parseInt(idRegStr));
                            psEval.setInt(3, idPaciente);
                            psEval.addBatch();
                        }
                        psEval.executeBatch();
                    }
                }

                con.commit();
                req.setAttribute("mensaje", "Factura " + numFactura + " generada y guardada en base de datos por L. " + total
                        + " con " + cantidadEvaluacionesAdjuntas + " evaluacion(es) del especialista importada(s).");

            } else if ("registrarPago".equals(accion)) {
                int idFactura = Integer.parseInt(req.getParameter("idFactura"));
                BigDecimal montoAbono = new BigDecimal(req.getParameter("montoPago"));
                String metodoPago = req.getParameter("metodoPago");
                String referencia = req.getParameter("referenciaPago");

                Usuario uLog = (Usuario) req.getSession().getAttribute("usuarioLogueado");
                String recibidoPor = (uLog != null) ? uLog.getNombreCompleto() : "Administracion";

                if (montoAbono.compareTo(BigDecimal.ZERO) <= 0) {
                    req.setAttribute("error", "El monto del pago debe ser mayor a L. 0.00.");
                    cargarDatos(req);
                    req.getRequestDispatcher("/WEB-INF/views/facturacion.jsp").forward(req, resp);
                    return;
                }

                con.setAutoCommit(false);
                BigDecimal totalFact = BigDecimal.ZERO;
                BigDecimal pagadoActual = BigDecimal.ZERO;
                String numFact = "";

                try (PreparedStatement ps = con.prepareStatement("SELECT numero_factura, total_lempiras, monto_pagado FROM facturas WHERE id_factura = ?")) {
                    ps.setInt(1, idFactura);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            con.rollback();
                            req.setAttribute("error", "La factura seleccionada no existe.");
                            cargarDatos(req);
                            req.getRequestDispatcher("/WEB-INF/views/facturacion.jsp").forward(req, resp);
                            return;
                        }
                        numFact = rs.getString("numero_factura");
                        totalFact = rs.getBigDecimal("total_lempiras");
                        pagadoActual = rs.getBigDecimal("monto_pagado");
                    }
                }

                BigDecimal saldo = totalFact.subtract(pagadoActual);
                if (montoAbono.compareTo(saldo) > 0) {
                    con.rollback();
                    req.setAttribute("error", "El monto recibido (L. " + montoAbono + ") supera el saldo pendiente de la factura (L. " + saldo + ").");
                    cargarDatos(req);
                    req.getRequestDispatcher("/WEB-INF/views/facturacion.jsp").forward(req, resp);
                    return;
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO pagos_factura (id_factura, monto_pagado, metodo_pago, referencia_pago, recibido_por) VALUES (?,?,?,?,?)")) {
                    ps.setInt(1, idFactura);
                    ps.setBigDecimal(2, montoAbono);
                    ps.setString(3, metodoPago);
                    ps.setString(4, referencia);
                    ps.setString(5, recibidoPor);
                    ps.executeUpdate();
                }

                BigDecimal nuevoPagado = pagadoActual.add(montoAbono);
                String nuevoEstado = (nuevoPagado.compareTo(totalFact) >= 0) ? "PAGADA" : "PARCIAL";

                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE facturas SET monto_pagado = ?, estado = ? WHERE id_factura = ?")) {
                    ps.setBigDecimal(1, nuevoPagado);
                    ps.setString(2, nuevoEstado);
                    ps.setInt(3, idFactura);
                    ps.executeUpdate();
                }

                con.commit();
                req.setAttribute("mensaje", "Pago de L. " + montoAbono + " aplicado a la factura " + numFact + ". Estado actual: " + nuevoEstado + ".");
            }
        } catch (Exception e) {
            req.setAttribute("error", "Error en facturacion/pagos: " + e.getMessage());
        }
        cargarDatos(req);
        req.getRequestDispatcher("/WEB-INF/views/facturacion.jsp").forward(req, resp);
    }
}
