package com.EspUniversitario.entities.enums;

public enum Pedido_Situacao {

	AGUARDANDO_PAGAMENTO(1),
	PAGO(2),
	ENVIADO(3),
	ENTREGADO(4),
	CANCELADO(5);
	
	private int code;
	
	private Pedido_Situacao(int code) {
		this.code = code;
	}
	
	public int getCode() {
		return code;
	}
	
	
	public static Pedido_Situacao valueOf(int code) {
		for(Pedido_Situacao value : Pedido_Situacao.values()) {
			if(value.getCode() == code) {
				return value;
			}
		}
	
		  throw new IllegalArgumentException("Invalid OrderStatus code"); 
	}
}
