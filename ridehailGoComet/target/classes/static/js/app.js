/**
 * RideHail Application Logic
 * Integrates with RideService.java & DriverService.java
 */

const API_BASE = '/v1/rides';

async function requestRide() {
    // 1. Capture Form Data
    const tenantId = document.getElementById('tenantId').value;
    const tier = document.getElementById('tier').value;
    const [lat, lng] = document.getElementById('pickupLocation').value.split(',').map(Number);
    const btn = document.querySelector('.btn-request');
    
    // 2. UI Loading State
    btn.innerText = "Processing...";
    btn.disabled = true;

    // 3. Construct Payload (Matches RideRequestDto)
    const payload = {
        riderId: 101, // Mocked Rider
        pickupLat: lat,
        pickupLng: lng,
        dropoffLat: lat + 0.05, // Mocked destination
        dropoffLng: lng + 0.05,
        tier: tier,
        paymentMethod: "CASH",
        idempotencyKey: crypto.randomUUID() // Crucial for your backend logic
    };

    try {
        const response = await fetch(API_BASE, {
            method: 'POST',
            headers: { 
                'Content-Type': 'application/json', 
                'X-Tenant-Id': tenantId 
            },
            body: JSON.stringify(payload)
        });

        if (!response.ok) throw new Error("Could not create ride");

        const trip = await response.json();
        
        // 4. Update UI and Start Polling
        updateUI(trip);
        startStatusPolling(trip.id, tenantId);

    } catch (error) {
        console.error("Booking Error:", error);
        btn.disabled = false;
        btn.innerText = "Retry Finding Driver";
        alert("Ride request failed. Please check your connection.");
    }
}

/**
 * Syncs the Trip object with the HTML elements
 */
function updateUI(trip) {
    const rideInfo = document.getElementById('rideInfo');
    const statusBadge = document.getElementById('status');
    const btn = document.querySelector('.btn-request');
    
    rideInfo.style.display = 'block';
    document.getElementById('tripId').innerText = trip.id;
    
    // Set Status
    statusBadge.innerText = trip.status;
    statusBadge.className = 'status-badge ' + trip.status;
    
    // Set Fare & Surge
    document.getElementById('fare').innerText = trip.fare.toFixed(2);
    const surgeLabel = document.getElementById('surgeLabel');
    if (trip.surgePricing > 1.0) {
        surgeLabel.style.display = 'block';
        surgeLabel.innerText = `⚡ ${trip.surgePricing}x Surge applied`;
    } else {
        surgeLabel.style.display = 'none';
    }

    // Handle Driver Assignment
    if (trip.status === 'ASSIGNED' || trip.status === 'IN_PROGRESS') {
        document.getElementById('driverSection').style.display = 'flex';
        document.getElementById('driverName').innerText = "Ramesh Kumar"; // Mocked until DTO is updated
        btn.innerText = "Driver Dispatched";
    } else if (trip.status === 'SEARCHING') {
        btn.innerText = "Searching for Drivers...";
    }
}

/**
 * Polls the backend for trip updates
 * In production, replace this with WebSocket (STOMP)
 */
function startStatusPolling(tripId, tenantId) {
    const pollInterval = setInterval(async () => {
        try {
            const res = await fetch(`${API_BASE}/${tripId}`, {
                headers: { 'X-Tenant-Id': tenantId }
            });
            
            if (!res.ok) return;

            const updatedTrip = await res.json();
            updateUI(updatedTrip);

            // Exit conditions
            const terminalStates = ['ASSIGNED', 'IN_PROGRESS', 'COMPLETED'];
            if (terminalStates.includes(updatedTrip.status)) {
                clearInterval(pollInterval);
            }
        } catch (e) {
            console.warn("Polling interrupted:", e);
        }
    }, 3000);
}