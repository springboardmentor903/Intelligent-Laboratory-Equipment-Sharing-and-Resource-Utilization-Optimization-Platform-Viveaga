
import { useEffect, useState } from "react";
import api from "../api";

export default function useEquipmentStats() {
    const [stats, setStats] = useState({
        total: "—",
        available: "—",
        booked: "—",
        maintenance: "—",
    });

    useEffect(() => {
        let cancelled = false;

        const getCount = async (params = {}) => {
            const response = await api.get("/equipment", {
                params: { page: 0, size: 1, ...params },
            });

            const data = response.data;

            if (typeof data?.totalElements === "number") {
                return data.totalElements;
            }

            if (Array.isArray(data?.content)) {
                return data.content.length;
            }

            if (Array.isArray(data)) {
                return data.length;
            }

            return 0;
        };

        const loadStats = async () => {
            const requests = await Promise.allSettled([
                getCount(),
                getCount({ status: "AVAILABLE" }),
                getCount({ status: "BOOKED" }),
                getCount({ status: "UNDER_MAINTENANCE" }),
            ]);

            if (cancelled) return;

            const values = requests.map((result) =>
                result.status === "fulfilled" ? result.value : "—"
            );

            setStats({
                total: values[0],
                available: values[1],
                booked: values[2],
                maintenance: values[3],
            });
        };

        loadStats();

        return () => {
            cancelled = true;
        };
    }, []);

    return stats;
}
