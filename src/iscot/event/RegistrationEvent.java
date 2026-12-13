package iscot.event;

import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.enums.Category;

import java.util.EnumSet;
import java.util.Set;

public class RegistrationEvent extends Event {
    private Type type;                                                      // Tipo de cliente remoto enum Type
    private String assignedDeviceID;
    private Set<Category> subscricoes = EnumSet.noneOf(Category.class);

    // Construtor usando a classe topo (Event) e adicionando o Type, uma vez que esta classe serve para
    // registar o tipo de evento
    public RegistrationEvent(Areas area, Type type) {
        super(area);
        this.type = type;
    }

    // Getter do enum Type
    public Type getType() {
        return type;
    }

    public RegistrationEvent(Areas area, Type type, Category... subscricoes){
        this(area,type);
        for( Category c : subscricoes){
            this.subscricoes.add(c);
        }
    }

    // Getter das categorias subscritas
    public Set<Category> getSubscricoes(){
        return subscricoes;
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
