import React, { useEffect, useMemo, useState } from 'react';
import { Alert, Button, CircularProgress } from '@mui/material';
import { Link } from 'react-router-dom';
import { deliveryApi, type Order } from '../../api/delivery.api';
import './delivery.css';

const DeliveryOverview: React.FC = () => {
  const [orders, setOrders] = useState<Order[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const fetchOrders = async () => {
      try {
        setOrders(await deliveryApi.getOrders());
      } catch (fetchError) {
        console.error('Lỗi lấy thống kê vận chuyển:', fetchError);
        setError('Không thể tải dữ liệu tổng quan vận chuyển. Vui lòng thử lại.');
      } finally {
        setLoading(false);
      }
    };

    fetchOrders();
  }, []);

  const stats = useMemo(() => {
    const countStatuses = (statuses: string[]) =>
      orders.filter(order => statuses.includes(order.orderStatus)).length;

    return [
      { label: 'Tổng đơn vận chuyển', value: orders.length, tone: 'blue' },
      { label: 'Chờ bàn giao', value: countStatuses(['READY_TO_SHIP']), tone: 'orange' },
      { label: 'Đang vận chuyển', value: countStatuses(['SHIPPED', 'SHIPPING']), tone: 'teal' },
      { label: 'Đã giao thành công', value: countStatuses(['DELIVERED']), tone: 'green' },
      { label: 'Giao thất bại', value: countStatuses(['FAILED_DELIVERY', 'DELIVERED_FAILED']), tone: 'red' },
    ];
  }, [orders]);

  return (
    <main className="delivery-overview">
      <header className="delivery-overview-header">
        <div>
          <h1>Tổng quan vận chuyển</h1>
          <p>Theo dõi nhanh tình hình các đơn hàng đang và đã giao.</p>
        </div>
        <Button component={Link} to="/delivery-dashboard/orders" variant="contained">
          Quản lý đơn hàng
        </Button>
      </header>

      {error && <Alert severity="error">{error}</Alert>}

      {loading ? (
        <div className="delivery-overview-loading" aria-label="Đang tải dữ liệu">
          <CircularProgress />
        </div>
      ) : !error ? (
        <section className="delivery-overview-stats" aria-label="Thống kê vận chuyển">
          {stats.map(stat => (
            <article className={`delivery-stat-card delivery-stat-${stat.tone}`} key={stat.label}>
              <span>{stat.label}</span>
              <strong>{stat.value.toLocaleString('vi-VN')}</strong>
            </article>
          ))}
        </section>
      ) : null}
    </main>
  );
};

export default DeliveryOverview;
