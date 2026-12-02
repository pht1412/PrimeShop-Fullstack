import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import api from '../api/api';
import { useAuth } from './AuthContext';

interface CartContextType {
  cartItemCount: number;
  updateCartCount: () => Promise<void>;
}

export const CartContext = createContext<CartContextType | null>(null);

export const CartProvider = ({ children }) => {
  const [cartItemCount, setCartItemCount] = useState(0);
  const { user } = useAuth();

  const updateCartCount = useCallback(async () => {
    try {
      const token = localStorage.getItem('token');
      if (!token) {
        setCartItemCount(0);
        return;
      }

      const response = await api.get('/cart/count');
      const count = Number(response.data);
      if (!Number.isFinite(count) || count < 0) {
        throw new Error('Invalid cart count returned by the API');
      }
      setCartItemCount(count);
    } catch (error) {
      console.error('Error fetching cart count:', error);
    }
  }, []);

  useEffect(() => {
    if (user) {
      updateCartCount();
    } else {
      setCartItemCount(0);
    }
  }, [user, updateCartCount]);

  return (
    <CartContext.Provider value={{ cartItemCount, updateCartCount }}>
      {children}
    </CartContext.Provider>
  );
};

export const useCart = () => {
  const context = useContext(CartContext);
  if (!context) {
    throw new Error('useCart must be used within a CartProvider');
  }
  return context;
};
