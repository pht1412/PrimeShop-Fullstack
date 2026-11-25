import React, { useEffect, useMemo, useState } from 'react';
import { Alert, Card, CardContent, FormControl, InputLabel, MenuItem, Select, Stack, Typography } from '@mui/material';
import '../../assets/css/admin.css';
import api from '../../api/api';
import { Revenue, RevenueOrder } from '../../types/revenue';

const currency = new Intl.NumberFormat('vi-VN', {
  style: 'currency',
  currency: 'VND',
  maximumFractionDigits: 0,
});

const monthLabels = [
  'Tháng 1', 'Tháng 2', 'Tháng 3', 'Tháng 4', 'Tháng 5', 'Tháng 6',
  'Tháng 7', 'Tháng 8', 'Tháng 9', 'Tháng 10', 'Tháng 11', 'Tháng 12',
];

const RevenueManager: React.FC = () => {
  const [revenues, setRevenues] = useState<Revenue[]>([]);
  const [revenueOrders, setRevenueOrders] = useState<RevenueOrder[]>([]);
  const [selectedYear, setSelectedYear] = useState(String(new Date().getFullYear()));
  const [selectedMonth, setSelectedMonth] = useState('all');
  const [ordersLoading, setOrdersLoading] = useState(true);
  const [error, setError] = useState('');
  const [ordersError, setOrdersError] = useState('');

  useEffect(() => {
    const fetchRevenues = async () => {
      setError('');
      try {
        const response = await api.get<Revenue[]>('/revenue/all');
        setRevenues(response.data);
      } catch (fetchError) {
        console.error('Lỗi khi tải doanh thu:', fetchError);
        setError('Không thể tải dữ liệu doanh thu. Vui lòng thử tải lại trang.');
      }
    };

    fetchRevenues();
  }, []);

  useEffect(() => {
    let cancelled = false;
    const fetchRevenueOrders = async () => {
      setOrdersLoading(true);
      setOrdersError('');
      try {
        const response = await api.get<RevenueOrder[]>('/admin/revenue/orders', {
          params: {
            year: selectedYear,
            month: selectedMonth === 'all' ? undefined : Number(selectedMonth),
          },
        });
        if (!cancelled) {
          setRevenueOrders(response.data);
        }
      } catch (fetchError) {
        console.error('Lỗi khi tải chi tiết đơn hàng doanh thu:', fetchError);
        if (!cancelled) {
          setOrdersError('Không thể tải danh sách đơn hàng giao thành công. Vui lòng thử tải lại trang.');
        }
      } finally {
        if (!cancelled) {
          setOrdersLoading(false);
        }
      }
    };

    fetchRevenueOrders();
    return () => {
      cancelled = true;
    };
  }, [selectedYear, selectedMonth]);

  const years = useMemo(() => {
    const availableYears = revenues.map((revenue) => revenue.period.slice(0, 4));
    return Array.from(new Set([String(new Date().getFullYear()), ...availableYears])).sort((a, b) => b.localeCompare(a));
  }, [revenues]);

  const filteredRevenues = useMemo(
    () => revenues.filter((revenue) =>
      revenue.period.startsWith(`${selectedYear}-`)
      && (selectedMonth === 'all' || revenue.period.slice(5, 7) === selectedMonth)
    ),
    [revenues, selectedYear, selectedMonth]
  );

  const totals = useMemo(() => filteredRevenues.reduce((result, revenue) => ({
    revenue: result.revenue + Number(revenue.totalRevenue || 0),
    profit: result.profit + Number(revenue.totalProfit || 0),
    orders: result.orders + Number(revenue.orderCount || 0),
  }), { revenue: 0, profit: 0, orders: 0 }), [filteredRevenues]);

  const formatCurrency = (amount: number) => currency.format(Number(amount || 0));

  return (
    <div className="admin-form">
      <h1>Thống kê doanh thu</h1>
      <p className="admin-desc">
        Theo dõi chi tiết từng đơn PrimeShop Official giao thành công. Các đơn cũ chưa có snapshot giá vốn sẽ hiển thị giá vốn và lợi nhuận là —.
      </p>

      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ my: 3 }}>
        <FormControl sx={{ minWidth: 150 }}>
          <InputLabel id="revenue-year-label">Năm</InputLabel>
          <Select
            labelId="revenue-year-label"
            value={selectedYear}
            label="Năm"
            onChange={(event) => setSelectedYear(event.target.value)}
          >
            {years.map((year) => <MenuItem key={year} value={year}>{year}</MenuItem>)}
          </Select>
        </FormControl>
        <FormControl sx={{ minWidth: 170 }}>
          <InputLabel id="revenue-month-label">Thời gian</InputLabel>
          <Select
            labelId="revenue-month-label"
            value={selectedMonth}
            label="Thời gian"
            onChange={(event) => setSelectedMonth(event.target.value)}
          >
            <MenuItem value="all">Cả năm</MenuItem>
            {monthLabels.map((label, index) => (
              <MenuItem key={label} value={String(index + 1).padStart(2, '0')}>{label}</MenuItem>
            ))}
          </Select>
        </FormControl>
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

      <div className="admin-grid">
        <Card><CardContent>
          <Typography color="text.secondary">Tổng doanh thu</Typography>
          <Typography variant="h5" fontWeight={700}>{formatCurrency(totals.revenue)}</Typography>
        </CardContent></Card>
        <Card><CardContent>
          <Typography color="text.secondary">Lợi nhuận</Typography>
          <Typography variant="h5" fontWeight={700}>{formatCurrency(totals.profit)}</Typography>
        </CardContent></Card>
        <Card><CardContent>
          <Typography color="text.secondary">Đơn hàng giao thành công</Typography>
          <Typography variant="h5" fontWeight={700}>{totals.orders.toLocaleString('vi-VN')}</Typography>
        </CardContent></Card>
      </div>

      <div className="table-container" style={{ marginTop: 24 }}>
        {ordersError ? (
          <Alert severity="error">{ordersError}</Alert>
        ) : ordersLoading ? (
          <p>Đang tải danh sách đơn hàng...</p>
        ) : revenueOrders.length === 0 ? (
          <p>Chưa có đơn hàng giao thành công cho khoảng thời gian này.</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Mã đơn</th>
                <th>Ngày giao thành công</th>
                <th>Sản phẩm</th>
                <th>Doanh thu</th>
                <th>Giá vốn</th>
                <th>Lợi nhuận</th>
              </tr>
            </thead>
            <tbody>
              {revenueOrders.map((order) => (
                <tr key={order.orderId}>
                  <td>#{order.orderId}</td>
                  <td>{order.deliveredAt ? new Date(order.deliveredAt).toLocaleString('vi-VN') : '—'}</td>
                  <td>{order.items.map((item) => `${item.productName} × ${item.quantity}`).join(', ') || '—'}</td>
                  <td>{formatCurrency(order.revenue)}</td>
                  <td>{order.costOfGoods == null ? '—' : formatCurrency(order.costOfGoods)}</td>
                  <td>{order.profit == null ? '—' : formatCurrency(order.profit)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
};

export default RevenueManager;
