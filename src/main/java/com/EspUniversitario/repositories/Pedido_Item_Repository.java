package com.EspUniversitario.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.EspUniversitario.entities.Pedido_Item;
import com.EspUniversitario.entities.pk.Pedido_Item_PK;

public interface Pedido_Item_Repository extends JpaRepository<Pedido_Item, Pedido_Item_PK >  {

}
