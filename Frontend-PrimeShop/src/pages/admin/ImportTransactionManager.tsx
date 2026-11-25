import React, { useEffect, useState } from 'react';
import '../../assets/css/admin.css';
import api from '../../api/api';
import { ImportTransaction } from '../../types/import-transaction';
import Swal from 'sweetalert2';

interface ProductOption {
  id: number;
  name: string;
  unitCost: number | null;
  shopName: string;
}

interface ImportTransactionResponse extends ImportTransaction {
  product?: { id: number; name: string };
  totalCost?: number;
}

const ImportTransactionManager: React.FC = () => {
  const [transactions, setTransactions] = useState<ImportTransactionResponse[]>([]);
  const [products, setProducts] = useState<ProductOption[]>([]);
  const [productId, setProductId] = useState('');
  const [quantity, setQuantity] = useState('');
  const [unitCost, setUnitCost] = useState('');
  const [supplierName, setSupplierName] = useState('');
  const [invoiceNumber, setInvoiceNumber] = useState('');
  const [notes, setNotes] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const loadData = async () => {
    setLoading(true);
    setError('');
    try {
      const [transactionResponse, productsResponse] = await Promise.all([
        api.get<ImportTransactionResponse[]>('/import-transactions/all'),
        api.get('/admin/product', { params: { page: 0, size: 100 } }),
      ]);
      setTransactions(transactionResponse.data);
      setProducts(productsResponse.data.content.filter(
        (product: ProductOption) => product.shopName === 'PrimeShop Official',
      ));
    } catch (loadError) {
      console.error('Lỗi khi tải dữ liệu nhập kho:', loadError);
      setError('Không thể tải dữ liệu nhập kho hoặc danh sách sản phẩm.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const selectedProduct = products.find((product) => String(product.id) === productId);

  const handleSubmit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      await api.post('/import-transactions', {
        productId: Number(productId),
        quantity: Number(quantity),
        unitCost: Number(unitCost),
        supplierName: supplierName.trim() || null,
        invoiceNumber: invoiceNumber.trim() || null,
        notes: notes.trim() || null,
      });
      await Swal.fire({
        title: 'Đã ghi nhận nhập kho',
        text: 'Tồn kho và giá vốn bình quân đã được cập nhật.',
        icon: 'success',
        confirmButtonText: 'Đóng',
      });
      setProductId('');
      setQuantity('');
      setUnitCost('');
      setSupplierName('');
      setInvoiceNumber('');
      setNotes('');
      await loadData();
    } catch (submitError) {
      console.error('Lỗi khi ghi nhận nhập kho:', submitError);
      const message = submitError.response?.data?.message
        || submitError.response?.data?.error
        || 'Không thể ghi nhận nhập kho.';
      setError(message);
      await Swal.fire({ title: 'Không thể nhập kho', text: message, icon: 'error' });
    } finally {
      setSaving(false);
    }
  };

  const formatMoney = (value: number | null | undefined) =>
    `${Number(value || 0).toLocaleString('vi-VN')} VNĐ`;

  return (
    <div className="admin-form">
      <h1>Quản lý nhập kho và giá vốn</h1>
      <p className="admin-desc">
        Nhập hàng cập nhật tồn kho và giá vốn bình quân gia quyền. Với sản phẩm cũ chưa có giá vốn,
        hãy khai báo giá vốn ban đầu trong Quản lý sản phẩm trước khi bán.
      </p>

      <form className="admin-form" onSubmit={handleSubmit}>
        <div className="form-group">
          <label htmlFor="import-product">Sản phẩm</label>
          <select
            id="import-product"
            value={productId}
            onChange={(event) => {
              setProductId(event.target.value);
              const product = products.find((item) => String(item.id) === event.target.value);
              setUnitCost(product?.unitCost ? String(product.unitCost) : '');
            }}
            required
          >
            <option value="">-- Chọn sản phẩm --</option>
            {products.map((product) => (
              <option key={product.id} value={product.id}>{product.name} (#{product.id})</option>
            ))}
          </select>
        </div>
        <div className="form-group">
          <label htmlFor="import-quantity">Số lượng nhập</label>
          <input
            id="import-quantity"
            type="number"
            min="1"
            step="1"
            value={quantity}
            onChange={(event) => setQuantity(event.target.value)}
            required
          />
        </div>
        <div className="form-group">
          <label htmlFor="import-unit-cost">Giá vốn đơn vị của lô nhập (VND)</label>
          <input
            id="import-unit-cost"
            type="number"
            min="0.01"
            step="0.01"
            value={unitCost}
            onChange={(event) => setUnitCost(event.target.value)}
            required
          />
          {selectedProduct?.unitCost != null && (
            <p>Giá vốn bình quân hiện tại: {formatMoney(selectedProduct.unitCost)}</p>
          )}
        </div>
        <div className="form-group">
          <label htmlFor="import-supplier">Nhà cung cấp</label>
          <input id="import-supplier" value={supplierName} onChange={(event) => setSupplierName(event.target.value)} />
        </div>
        <div className="form-group">
          <label htmlFor="import-invoice">Số hóa đơn</label>
          <input id="import-invoice" value={invoiceNumber} onChange={(event) => setInvoiceNumber(event.target.value)} />
        </div>
        <div className="form-group">
          <label htmlFor="import-notes">Ghi chú</label>
          <textarea id="import-notes" value={notes} onChange={(event) => setNotes(event.target.value)} />
        </div>
        {error && <p role="alert" className="admin-error">{error}</p>}
        <button type="submit" className="btn btn-primary" disabled={saving || products.length === 0}>
          {saving ? 'Đang lưu...' : 'Ghi nhận nhập kho'}
        </button>
      </form>

      <div className="table-container">
        {loading ? (
          <p>Đang tải giao dịch nhập kho...</p>
        ) : transactions.length === 0 ? (
          <p>Chưa có giao dịch nhập kho nào.</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Sản phẩm</th>
                <th>Số lượng</th>
                <th>Giá vốn đơn vị</th>
                <th>Tổng tiền</th>
                <th>Ngày nhập</th>
                <th>Nhà cung cấp</th>
                <th>Số hóa đơn</th>
              </tr>
            </thead>
            <tbody>
              {transactions.map((transaction) => (
                <tr key={transaction.id}>
                  <td>{transaction.product?.name || `#${transaction.product?.id ?? transaction.productId}`}</td>
                  <td>{transaction.quantity}</td>
                  <td>{formatMoney(transaction.unitCost)}</td>
                  <td>{formatMoney(transaction.totalCost ?? transaction.unitCost * transaction.quantity)}</td>
                  <td>{transaction.importDate ? new Date(transaction.importDate).toLocaleString('vi-VN') : '—'}</td>
                  <td>{transaction.supplierName || '—'}</td>
                  <td>{transaction.invoiceNumber || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
};

export default ImportTransactionManager;
