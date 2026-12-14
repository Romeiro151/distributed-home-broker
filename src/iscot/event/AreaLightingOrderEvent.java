package iscot.event;

import iscot.enums.Areas;
import iscot.enums.TipoOrdem;

// Classe que representa a leitura dos eventos e emitirão ordens de alto nível.
public class AreaLightingOrderEvent extends HighOrderLevelEvent {
    private boolean isOn;
    private double intensity;                       // Variável para ver se está ativo

    // Construtor usando a classe pai (HighOrderLevelEvent) e do estado do cliente
    public AreaLightingOrderEvent(Areas area, boolean isOn, double intensity) {
        super(area);
        this.isOn = isOn;
        this.intensity = intensity;
    }

    // Getter da variável isOn
    public boolean isOn() {
        return isOn;
    }

    //Getter da intensidaed
    public double getIntensity(){
        return intensity;
    }

    // To String
    @Override
    public String toString(){
        return "Lightning - [" + super.toString() + "] - Action: " + (isOn ? "TURN ON" : "TURN OFF");
    }

    @Override
    public TipoOrdem getTipoOrdem() {
        return TipoOrdem.ILUMINACAO;
    }
}
