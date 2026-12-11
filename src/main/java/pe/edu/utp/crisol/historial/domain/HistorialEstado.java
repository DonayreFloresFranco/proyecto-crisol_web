package pe.edu.utp.crisol.historial.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "historial_estado")
public class HistorialEstado {

    public static final String TIPO_SOLICITUD = "SOLICITUD";
    public static final String TIPO_COTIZACION = "COTIZACION";
    public static final String TIPO_PEDIDO = "PEDIDO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_historial")
    private Integer id;

    @Column(name = "tipo_entidad", nullable = false, length = 15)
    private String tipoEntidad;

    @Column(name = "id_entidad", nullable = false)
    private Integer idEntidad;

    @Column(name = "estado_anterior", length = 30)
    private String estadoAnterior;

    @Column(name = "estado_nuevo", nullable = false, length = 30)
    private String estadoNuevo;

    @Column(name = "fecha_cambio", nullable = false)
    private LocalDateTime fechaCambio;

    @Column(name = "id_usuario", nullable = false)
    private Integer usuarioId;

    protected HistorialEstado() {
    }

    public HistorialEstado(String tipoEntidad, Integer idEntidad, String estadoAnterior,
                           String estadoNuevo, LocalDateTime fechaCambio, Integer usuarioId) {
        this.tipoEntidad = tipoEntidad;
        this.idEntidad = idEntidad;
        this.estadoAnterior = estadoAnterior;
        this.estadoNuevo = estadoNuevo;
        this.fechaCambio = fechaCambio;
        this.usuarioId = usuarioId;
    }

    public Integer getId() {
        return id;
    }

    public String getTipoEntidad() {
        return tipoEntidad;
    }

    public Integer getIdEntidad() {
        return idEntidad;
    }

    public String getEstadoAnterior() {
        return estadoAnterior;
    }

    public String getEstadoNuevo() {
        return estadoNuevo;
    }

    public LocalDateTime getFechaCambio() {
        return fechaCambio;
    }

    public Integer getUsuarioId() {
        return usuarioId;
    }
}
