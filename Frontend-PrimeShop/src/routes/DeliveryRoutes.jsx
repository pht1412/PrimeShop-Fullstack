import { Routes, Route } from "react-router-dom";
import DeliveryLayout from "../layouts/DeliveryLayout";
import DeliveryDashboard from "../pages/delivery/DeliveryDashboard";
import DeliveryOverview from "../pages/delivery/DeliveryOverview";

const DeliveryRoutes = () => {
  return (
    <Routes>
      <Route path="/" element={<DeliveryLayout />}>
        <Route index element={<DeliveryOverview />} />
        <Route path="dashboard" element={<DeliveryOverview />} />
        <Route path="orders" element={<DeliveryDashboard />} />
        <Route path="history" element={<DeliveryDashboard />} />
      </Route>
    </Routes>
  );
};

export default DeliveryRoutes;