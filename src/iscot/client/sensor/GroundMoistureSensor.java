package iscot.client.sensor;

import java.awt.BorderLayout;
import java.io.IOException;
import java.net.UnknownHostException;

import javax.swing.JFrame;
import javax.swing.JPanel;
import iscot.client.gui.SensorControl;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.event.GroundMoistureSensorEvent;

import iscot.client.Client;

public class GroundMoistureSensor extends Client{

	/**
	 * 
	 * @param server address and port
	 * @param roomName: string
	 * @throws IOException 
	 * @throws UnknownHostException 
	 * @throws NumberFormatException 
	 * @throws InterruptedException 
	 */

	public GroundMoistureSensor(String ip, int port, Areas area) throws ClassNotFoundException, IOException{
		super(ip, port, Type.SENSOR, area);
	}

	public static void main(String[] args) throws NumberFormatException, UnknownHostException, IOException, InterruptedException, ClassNotFoundException {
		if(args.length!=3) {
			System.err.println("Invalid arguments!");
		}
		else {
			
			Areas area=Areas.valueOf(args[2]);
			
			// TODO connect to server
			GroundMoistureSensor client = new GroundMoistureSensor(args[0], Integer.parseInt(args[1]), area);

			// TODO register with the server
			client.registerWithServer();

			JFrame janela = new JFrame("Humidade do solo em "+area);
			janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

			
			// Criar os componentes gráficos
			JPanel painel=new JPanel();
			painel.setLayout(new BorderLayout());
			SensorControl sensorControl= new SensorControl( "💧", "Humidade do solo - "+area, "%",
				    0, 100, 1, 50,
				    valor -> {
				    	// TODO handle change in sensor
				    	GroundMoistureSensorEvent gmse = new GroundMoistureSensorEvent(area, valor);
						System.out.println("GroundMoistureSensorEvent: " + gmse.getValue() + "% na área - " + gmse.getArea());

						// Fase 6
						try {
							client.sendEvent(gmse);
						} catch (IOException e) {
							e.printStackTrace();
						}
				    });
			painel.add(sensorControl,BorderLayout.CENTER);
			janela.setContentPane(painel);
			janela.setLocation(600, 400);
			janela.setMinimumSize(janela.getSize());
			janela.pack();
			janela.setVisible(true);
			
		}
	}

}
