document.addEventListener('DOMContentLoaded', () => {
    // 1. Mobile sidebar drawer toggle + backdrop close
    const toggleBtn = document.getElementById('sidebarToggle');
    const sidebar = document.getElementById('hmsSidebar');
    const closeBtn = document.getElementById('sidebarClose');

    if (toggleBtn && sidebar) {
        toggleBtn.addEventListener('click', () => sidebar.classList.toggle('show'));
    }
    if (closeBtn && sidebar) {
        closeBtn.addEventListener('click', () => sidebar.classList.remove('show'));
    }

    // 2. Client-side table search filter (supports any #tableSearch + #searchableTable)
    const searchInput = document.getElementById('tableSearch');
    const searchableTable = document.getElementById('searchableTable');
    if (searchInput && searchableTable) {
        searchInput.addEventListener('input', () => {
            const query = searchInput.value.toLowerCase().trim();
            const rows = searchableTable.querySelectorAll('tbody tr');
            rows.forEach((row) => {
                if (row.dataset.emptyRow === 'true') return;
                const text = row.textContent.toLowerCase();
                row.style.display = text.includes(query) ? '' : 'none';
            });
        });
    }

    // 3. Client-side card grid filter (for Department / Doctor directories)
    const cardSearchInput = document.getElementById('cardSearchInput');
    const filterCards = document.querySelectorAll('[data-filter-card]');
    const noSearchResults = document.getElementById('noSearchResults');
    if (cardSearchInput && filterCards.length > 0) {
        cardSearchInput.addEventListener('input', () => {
            const query = cardSearchInput.value.toLowerCase().trim();
            let visibleCount = 0;
            filterCards.forEach((card) => {
                const text = card.textContent.toLowerCase();
                const match = text.includes(query);
                card.style.display = match ? '' : 'none';
                if (match) visibleCount++;
            });
            if (noSearchResults) {
                noSearchResults.classList.toggle('d-none', visibleCount > 0);
            }
        });
    }

    // 4. Password visibility toggle on Login & Register
    document.querySelectorAll('[data-toggle-password]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const targetId = btn.getAttribute('data-toggle-password');
            const input = document.getElementById(targetId);
            if (!input) return;
            const isPassword = input.type === 'password';
            input.type = isPassword ? 'text' : 'password';
            const icon = btn.querySelector('i');
            if (icon) {
                icon.className = isPassword ? 'bi bi-eye-slash' : 'bi bi-eye';
            }
        });
    });

    // 5. Demo credential quick-fill buttons on Login page
    document.querySelectorAll('[data-demo-email]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const emailInput = document.getElementById('loginEmail');
            const passwordInput = document.getElementById('loginPassword');
            if (emailInput && passwordInput) {
                emailInput.value = btn.getAttribute('data-demo-email');
                passwordInput.value = btn.getAttribute('data-demo-password');
                emailInput.focus();
            }
        });
    });

    // 6. Dynamic Department -> Doctor dropdown & Live Summary on Patient Booking Page
    const departmentSelect = document.getElementById('departmentSelect');
    const doctorSelect = document.getElementById('doctorSelect');
    const doctorInfoBox = document.getElementById('doctorInfoBox');
    const summaryDoctor = document.getElementById('summaryDoctor');
    const summaryFee = document.getElementById('summaryFee');
    const summarySchedule = document.getElementById('summarySchedule');
    const summaryDate = document.getElementById('summaryDate');
    const summaryTime = document.getElementById('summaryTime');
    const dateInput = document.getElementById('appointmentDateInput');
    const timeInput = document.getElementById('appointmentTimeInput');

    if (departmentSelect && doctorSelect) {
        const updateDoctorPreview = () => {
            const selected = doctorSelect.options[doctorSelect.selectedIndex];
            const hasDoc = selected && selected.value && selected.dataset.fee;

            if (doctorInfoBox) {
                if (hasDoc) {
                    doctorInfoBox.classList.remove('d-none');
                    doctorInfoBox.innerHTML =
                        `<i class="bi bi-info-circle-fill me-2 text-hms-primary"></i>` +
                        `<strong>Fee:</strong> $${selected.dataset.fee} &bull; ` +
                        `<strong>Days:</strong> ${selected.dataset.days} &bull; ` +
                        `<strong>Hours:</strong> ${selected.dataset.slot}`;
                } else {
                    doctorInfoBox.classList.add('d-none');
                }
            }

            if (summaryDoctor && summaryFee && summarySchedule) {
                if (hasDoc) {
                    summaryDoctor.textContent = selected.textContent.split('(')[0].trim();
                    summaryFee.textContent = `$${selected.dataset.fee}`;
                    summarySchedule.textContent = `${selected.dataset.days} (${selected.dataset.slot})`;
                } else {
                    summaryDoctor.textContent = 'Not selected yet';
                    summaryFee.textContent = '$0.00';
                    summarySchedule.textContent = 'Select a doctor';
                }
            }
        };

        departmentSelect.addEventListener('change', async () => {
            const deptId = departmentSelect.value;
            doctorSelect.innerHTML = '<option value="">Loading specialists...</option>';
            try {
                const url = deptId ? `/api/doctors?departmentId=${encodeURIComponent(deptId)}` : '/api/doctors';
                const response = await fetch(url);
                const doctors = await response.json();

                doctorSelect.innerHTML = '<option value="">-- Select Specialist --</option>';
                doctors.forEach((doc) => {
                    const opt = document.createElement('option');
                    opt.value = doc.id;
                    opt.textContent = `${doc.fullName} (${doc.specialization}) - $${doc.consultationFee}`;
                    opt.dataset.fee = doc.consultationFee;
                    opt.dataset.days = doc.availableDays;
                    opt.dataset.slot = doc.availableTimeSlot;
                    doctorSelect.appendChild(opt);
                });
                updateDoctorPreview();
            } catch (err) {
                doctorSelect.innerHTML = '<option value="">Unable to load doctors</option>';
            }
        });

        doctorSelect.addEventListener('change', () => {
            updateDoctorPreview();
            refreshBookedSlots();
        });
        updateDoctorPreview();
    }

    const slotChips = document.querySelectorAll('[data-time-slot]');
    const refreshBookedSlots = async () => {
        if (!doctorSelect || !dateInput || slotChips.length === 0) return;
        const docId = doctorSelect.value;
        const dateVal = dateInput.value;

        slotChips.forEach((chip) => {
            if (!chip.dataset.label) {
                chip.dataset.label = chip.textContent.trim();
            }
            chip.disabled = false;
            chip.textContent = chip.dataset.label;
            chip.classList.remove('btn-secondary', 'opacity-50');
        });

        if (!docId || !dateVal) return;

        try {
            const resp = await fetch(`/api/doctors/${encodeURIComponent(docId)}/booked-slots?date=${encodeURIComponent(dateVal)}`);
            if (!resp.ok) return;
            const booked = await resp.json();
            slotChips.forEach((chip) => {
                const slot = chip.getAttribute('data-time-slot');
                if (booked.includes(slot)) {
                    chip.disabled = true;
                    chip.textContent = `${chip.dataset.label} (Booked)`;
                    chip.classList.remove('btn-hms', 'btn-outline-hms');
                    chip.classList.add('btn-secondary', 'opacity-50');
                }
            });
        } catch (err) {
            // Ignore slot lookup failure; server validates on submit
        }
    };

    if (dateInput && summaryDate) {
        const syncDate = () => {
            summaryDate.textContent = dateInput.value || 'Choose a date';
            refreshBookedSlots();
        };
        dateInput.addEventListener('change', syncDate);
        syncDate();
    }

    if (timeInput && summaryTime) {
        const syncTime = () => {
            summaryTime.textContent = timeInput.value || 'Choose a time';
        };
        timeInput.addEventListener('change', syncTime);
        syncTime();
    }

    // 7. Quick Time Slot Chips on Booking Page
    slotChips.forEach((chip) => {
        chip.addEventListener('click', () => {
            if (!timeInput || chip.disabled) return;
            timeInput.value = chip.getAttribute('data-time-slot');
            timeInput.dispatchEvent(new Event('change'));
            slotChips.forEach((c) => {
                if (!c.disabled) {
                    c.classList.remove('btn-hms');
                    c.classList.add('btn-outline-hms');
                }
            });
            chip.classList.remove('btn-outline-hms');
            chip.classList.add('btn-hms');
        });
    });

    // 8. Hero Segmented Search (Landing Page -> /departments or /doctors?q=...)
    const heroSearchForm = document.getElementById('heroSearchForm');
    const heroSearchInput = document.getElementById('heroSearchInput');
    const heroTabs = document.querySelectorAll('[data-hero-tab]');
    let heroSearchTarget = '/departments';

    if (heroTabs.length > 0 && heroSearchInput) {
        heroTabs.forEach((tab) => {
            tab.addEventListener('click', () => {
                heroTabs.forEach((t) => t.classList.remove('active'));
                tab.classList.add('active');
                const mode = tab.getAttribute('data-hero-tab');
                heroSearchTarget = mode === 'doctors' ? '/doctors' : '/departments';
                heroSearchInput.placeholder = mode === 'doctors'
                    ? 'e.g., Dr. Sharma, Cardiology, Neurology...'
                    : 'e.g., Cardiology, Neurology, Orthopedics...';
            });
        });
    }

    if (heroSearchForm && heroSearchInput) {
        heroSearchForm.addEventListener('submit', (e) => {
            e.preventDefault();
            const q = heroSearchInput.value.trim();
            const url = q ? `${heroSearchTarget}?q=${encodeURIComponent(q)}` : heroSearchTarget;
            window.location.href = url;
        });
    }

    // 9. Pre-fill directory card search when navigated with ?q=...
    if (cardSearchInput) {
        const params = new URLSearchParams(window.location.search);
        const query = params.get('q');
        if (query) {
            cardSearchInput.value = query;
            cardSearchInput.dispatchEvent(new Event('input'));
        }
    }

    // 10. Scroll-triggered section reveal (appears only as user scrolls down)
    const revealEls = document.querySelectorAll('[data-reveal]');
    if (revealEls.length > 0) {
        if ('IntersectionObserver' in window) {
            const observer = new IntersectionObserver((entries, obs) => {
                entries.forEach((entry) => {
                    if (entry.isIntersecting) {
                        entry.target.classList.add('is-visible');
                        obs.unobserve(entry.target);
                    }
                });
            }, {
                threshold: 0.05,
                rootMargin: '0px 0px -40px 0px'
            });

            revealEls.forEach((el) => observer.observe(el));
        } else {
            revealEls.forEach((el) => el.classList.add('is-visible'));
        }
    }
});
