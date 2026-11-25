export interface Revenue {
  id: number;
  createdAt: string;
  exportCount: number;
  exportProfit: number;
  exportRevenue: number;
  orderCount: number;
  orderProfit: number;
  orderRevenue: number;
  period: string;
  profitMargin: number;
  totalProfit: number;
  totalRevenue: number;
  updatedAt: string;
}

export interface RevenueOrder {
  orderId: number;
  deliveredAt: string;
  revenue: number;
  costOfGoods: number | null;
  profit: number | null;
  items: Array<{
    productName: string;
    quantity: number;
    totalPrice: number;
  }>;
}