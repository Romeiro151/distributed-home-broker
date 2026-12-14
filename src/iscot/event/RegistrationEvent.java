package iscot.event;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.enums.TipoOrdem;

public class RegistrationEvent extends Event {
    private Type type;                                                      // Tipo de cliente remoto enum Type
    private String assignedDeviceID;
    private TipoOrdem tipoOrdem;                                            // só usado pelos atuadores

    // Construtor usando a classe topo (Event) e adicionando o Type, uma vez que esta classe serve para
    // registar o tipo de evento
    public RegistrationEvent(Areas area, Type type) {
        super(area);
        this.type = type;
    }

    // Construtor para atuadores: indica que tipo de ordem quer receber
    public RegistrationEvent(Areas area, Type type, TipoOrdem tipoOrdem) {
        this(area, type);
        this.tipoOrdem = tipoOrdem;
    }

    public TipoOrdem getTipoOrdem() {
        return tipoOrdem;
    }

    // Getter do enum Type
    public Type getType() {
        return type;
    }

    // Getter da String ID
    public String getAssignedDeviceID(){
        return assignedDeviceID;
    }

    // Setter da String ID
    public void setAssignedDeviceID(String assignedDeviceID){
        this.assignedDeviceID = assignedDeviceID;
    }

    // To String
    @Override
    public String toString() {
        return "Cliente " + type + "na área " + getArea();
    }
}
