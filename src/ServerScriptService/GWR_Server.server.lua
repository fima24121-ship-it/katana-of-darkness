local Players = game:GetService("Players")
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local DataStoreService = game:GetService("DataStoreService")
local Lighting = game:GetService("Lighting")
local TweenService = game:GetService("TweenService")
local ServerStorage = game:GetService("ServerStorage")

local Config = require(ReplicatedStorage:WaitForChild("Shared"):WaitForChild("Config"))
local Store = DataStoreService:GetDataStore("GWR_PlayerData_v1")

local remotes = ReplicatedStorage:FindFirstChild("GWR_Remotes") or Instance.new("Folder")
remotes.Name = "GWR_Remotes"
remotes.Parent = ReplicatedStorage

local function remote(name)
    local obj = remotes:FindFirstChild(name) or Instance.new("RemoteEvent")
    obj.Name = name
    obj.Parent = remotes
    return obj
end

local StateUpdate = remote("StateUpdate")
local Toast = remote("Toast")
local BuySeeds = remote("BuySeeds")

local playerData = {}
local playerPlots = {}
local plotsFolder
local missingAssetWarnings = {}

local function makePart(parent, name, size, position, color, material)
    local p = Instance.new("Part")
    p.Name = name
    p.Size = size
    p.Position = position
    p.Anchored = true
    p.TopSurface = Enum.SurfaceType.Smooth
    p.BottomSurface = Enum.SurfaceType.Smooth
    p.Color = color
    p.Material = material or Enum.Material.SmoothPlastic
    p.Parent = parent
    return p
end


-- Imported Blender meshes live in ServerStorage/GWR_Assets.
local function getArtAsset(name)
    local folder = ServerStorage:FindFirstChild("GWR_Assets")
    return folder and folder:FindFirstChild(name) or nil
end

local function placeArtAsset(name, parent, targetCFrame, scale, canCollide)
    local template = getArtAsset(name)
    if not template then
        if not missingAssetWarnings[name] then
            missingAssetWarnings[name] = true
            warn("[GWR] Missing custom mesh asset: ServerStorage/GWR_Assets/" .. name)
        end
        return nil
    end
    local clone = template:Clone()
    clone.Name = name
    clone.Parent = parent
    if clone:IsA("Model") then
        if scale and scale ~= 1 then
            local ok, err = pcall(function() clone:ScaleTo(scale) end)
            if not ok then warn("[GWR] Could not scale " .. name .. ": " .. tostring(err)) end
        end
        clone:PivotTo(targetCFrame)
    elseif clone:IsA("BasePart") then
        if scale and scale ~= 1 then clone.Size *= scale end
        clone.CFrame = targetCFrame
    end
    for _, descendant in ipairs(clone:GetDescendants()) do
        if descendant:IsA("BasePart") then
            descendant.Anchored = true
            descendant.CanCollide = canCollide == true
            descendant.CanTouch = false
        end
    end
    if clone:IsA("BasePart") then
        clone.Anchored = true
        clone.CanCollide = canCollide == true
        clone.CanTouch = false
    end
    return clone
end

local function setupLighting()
    Lighting.Technology = Enum.Technology.Future
    Lighting.Brightness = 3
    Lighting.ClockTime = 14
    Lighting.Ambient = Color3.fromRGB(115, 125, 155)
    Lighting.OutdoorAmbient = Color3.fromRGB(145, 165, 195)

    local bloom = Lighting:FindFirstChildOfClass("BloomEffect") or Instance.new("BloomEffect")
    bloom.Intensity = 0.45
    bloom.Size = 28
    bloom.Threshold = 1.1
    bloom.Parent = Lighting

    local cc = Lighting:FindFirstChildOfClass("ColorCorrectionEffect") or Instance.new("ColorCorrectionEffect")
    cc.Brightness = 0.04
    cc.Contrast = 0.18
    cc.Saturation = 0.22
    cc.TintColor = Color3.fromRGB(255, 245, 225)
    cc.Parent = Lighting

    local atmosphere = Lighting:FindFirstChildOfClass("Atmosphere") or Instance.new("Atmosphere")
    atmosphere.Density = 0.28
    atmosphere.Offset = 0.15
    atmosphere.Color = Color3.fromRGB(190, 220, 255)
    atmosphere.Decay = Color3.fromRGB(110, 135, 190)
    atmosphere.Glare = 0.25
    atmosphere.Haze = 1.2
    atmosphere.Parent = Lighting
end

local function createPlant(box, plantedAt)
    local previous = box:FindFirstChild("PlantVisual")
    if previous then previous:Destroy() end

    local elapsed = math.max(0, os.time() - plantedAt)
    local progress = math.clamp(elapsed / Config.GROW_TIME, 0, 1)
    local stage = math.clamp(math.floor(progress * 3) + 1, 1, 4)
    local plant = Instance.new("Folder")
    plant.Name = "PlantVisual"
    plant.Parent = box

    -- The plant grows from a tiny sprout to its full authored mesh size.
    -- The imported model pivot is at soil level, so it grows upward in place.
    local initialScale = 0.08 + progress * 0.82
    local soilY = box.Position.Y + 1.275
    local model = placeArtAsset("GWR_Flower_Plant", plant,
        CFrame.new(box.Position.X, soilY, box.Position.Z), initialScale, false)
    if not model then
        plant:Destroy()
        return
    end
    plant:SetAttribute("Stage", stage)
    plant:SetAttribute("PlantedAt", plantedAt)
    plant:SetAttribute("GrowthProgress", progress)

    local remaining = math.max(0, Config.GROW_TIME - elapsed)
    if remaining > 0 and model:IsA("Model") then
        local growth = Instance.new("NumberValue")
        growth.Name = "GrowthScale"
        growth.Value = initialScale
        growth.Parent = plant
        local connection
        connection = growth.Changed:Connect(function(value)
            if model.Parent then
                model:ScaleTo(value)
                plant:SetAttribute("GrowthProgress",
                    math.clamp((value - 0.08) / 0.82, 0, 1))
            else
                if connection then connection:Disconnect() end
                growth:Destroy()
            end
        end)
        local tween = TweenService:Create(
            growth,
            TweenInfo.new(remaining, Enum.EasingStyle.Linear, Enum.EasingDirection.Out),
            { Value = 0.90 }
        )
        tween.Completed:Connect(function()
            if connection then connection:Disconnect() end
            if growth.Parent then growth:Destroy() end
        end)
        tween:Play()
    end
end

local currentWeather = "Sunny"

local function updateBoxPrompt(box, data)
    local prompt = box:FindFirstChildOfClass("ProximityPrompt")
    if not prompt then
        prompt = Instance.new("ProximityPrompt")
        prompt.ActionText = "Plant seed"
        prompt.ObjectText = "Soil box"
        prompt.HoldDuration = 0.25
        prompt.MaxActivationDistance = 10
        prompt.Parent = box
    end

    local function refresh()
        if data.plantedAt then
            local elapsed = os.time() - data.plantedAt
            if elapsed >= Config.GROW_TIME then
                prompt.ActionText = "Harvest"
                prompt.ObjectText = "Ready to harvest"
            else
                prompt.ActionText = "Inspect"
                prompt.ObjectText = "Growing: " .. math.floor(elapsed / Config.GROW_TIME * 100) .. "%"
            end
        else
            prompt.ActionText = "Plant seed"
            prompt.ObjectText = "Empty soil box"
        end
    end
    refresh()

    prompt.Triggered:Connect(function(player)
        if player ~= data.owner then return end
        local stats = playerData[player]
        if not stats then return end

        if not data.plantedAt then
            if stats.seeds <= 0 then
                Toast:FireClient(player, "No seeds! Buy some from the shop.")
                return
            end
            stats.seeds -= 1
            data.plantedAt = os.time()
            createPlant(box, data.plantedAt)
            Toast:FireClient(player, "Seed planted! Keep an eye on the weather.")
        elseif os.time() - data.plantedAt >= Config.GROW_TIME then
            stats.coins += Config.HARVEST_REWARD
            data.plantedAt = nil
            local visual = box:FindFirstChild("PlantVisual")
            if visual then visual:Destroy() end
            Toast:FireClient(player, "+" .. Config.HARVEST_REWARD .. " coins!")
        else
            local remaining = Config.GROW_TIME - (os.time() - data.plantedAt)
            Toast:FireClient(player, "Still growing — " .. remaining .. " seconds left.")
        end
        refresh()
        StateUpdate:FireClient(player, stats.coins, stats.seeds, currentWeather)
    end)
end

local function addAuthoredNature(parent, center, radius, seed)
    -- Authored Blender tree meshes replace the previous Roblox Part-based tree kit.
    local rng = Random.new(seed)
    local variants = {"GWR_Tree_Variant_1", "GWR_Tree_Variant_2", "GWR_Tree_Variant_3"}
    local placed = 0
    for i = 1, 48 do
        if placed >= 22 then break end
        local angle = (i / 48) * math.pi * 2 + rng:NextNumber(-0.035, 0.035)
        local distance = rng:NextNumber(radius * 0.76, radius * 0.9)
        local x = center.X + math.cos(angle) * distance
        local z = center.Z + math.sin(angle) * distance

        -- Keep trees away from the six playable garage footprints.
        local clearOfPlots = true
        for plotIndex = 1, Config.PLOT_COUNT do
            local plotX = ((plotIndex - 1) % 3 - 1) * 58
            local plotZ = (math.floor((plotIndex - 1) / 3) - 0.5) * 62
            if (x - plotX) ^ 2 + (z - plotZ) ^ 2 < 27 ^ 2 then
                clearOfPlots = false
                break
            end
        end

        if clearOfPlots then
            placed += 1
            local variant = variants[(placed - 1) % #variants + 1]
            local scale = rng:NextNumber(0.78, 1.18)
            placeArtAsset(variant, parent,
                CFrame.new(x, 0, z) * CFrame.Angles(0, rng:NextNumber(0, math.pi * 2), 0), scale, true)
        end
    end

    -- A pair of separate sculpted hill meshes adds real height variation beyond the island rim.
    placeArtAsset("GWR_Hill_Sculpted", parent, CFrame.new(-5, 0, -57), 0.72, true)
    placeArtAsset("GWR_Hill_Sculpted", parent, CFrame.new(5, 0, 57) * CFrame.Angles(0, math.rad(165), 0), 0.72, true)
end

local function createCloudLayer(parent)
    local cloudFolder = Instance.new("Folder")
    cloudFolder.Name = "SoftMovingClouds"
    cloudFolder.Parent = parent

    local rng = Random.new(8128)
    local cloudWhite = Color3.fromRGB(250, 252, 255)
    local cloudShade = Color3.fromRGB(194, 211, 235)

    for cloudIndex = 1, 12 do
        local cloud = Instance.new("Model")
        cloud.Name = "PuffyCloud_" .. cloudIndex
        cloud.Parent = cloudFolder

        local x = rng:NextNumber(-145, 145)
        local z = rng:NextNumber(-120, 120)
        local y = rng:NextNumber(39, 55)
        local scale = rng:NextNumber(0.85, 1.45)
        local puffCount = rng:NextInteger(6, 9)
        local puffs = {}

        -- Soft blue-grey lower lobes create a gentle shaded underside.
        for puff = 1, puffCount do
            local angle = (puff - 1) / puffCount * math.pi * 2
            local spread = rng:NextNumber(2.1, 3.8) * scale
            local size = rng:NextNumber(5.5, 8.5) * scale
            local offset = Vector3.new(math.cos(angle) * spread, rng:NextNumber(-0.7, 0.1), math.sin(angle) * spread)
            local shadow = makePart(cloud, "SoftShadow_" .. puff, Vector3.new(size * 1.08, size * 0.62, size * 0.92), Vector3.new(x, y - 1.15 * scale, z) + offset, cloudShade, Enum.Material.SmoothPlastic)
            shadow.Shape = Enum.PartType.Ball
            shadow.Transparency = 0.2
            shadow.CanCollide = false
            shadow.CanTouch = false
            shadow.CanQuery = false
            table.insert(puffs, shadow)
        end

        -- Overlapping white spheres make one broad, fluffy cloud silhouette.
        local centerSize = rng:NextNumber(8.5, 11) * scale
        local center = makePart(cloud, "CloudHeart", Vector3.new(centerSize * 1.25, centerSize * 0.78, centerSize), Vector3.new(x, y, z), cloudWhite, Enum.Material.SmoothPlastic)
        center.Shape = Enum.PartType.Ball
        center.CanCollide = false
        center.CanTouch = false
        center.CanQuery = false
        table.insert(puffs, center)

        for puff = 1, puffCount do
            local angle = (puff - 1) / puffCount * math.pi * 2
            local spread = rng:NextNumber(2.2, 4.2) * scale
            local size = rng:NextNumber(5.2, 8.2) * scale
            local offset = Vector3.new(math.cos(angle) * spread, rng:NextNumber(0.25, 1.65) * scale, math.sin(angle) * spread)
            local part = makePart(cloud, "CloudPuff_" .. puff, Vector3.new(size * 1.12, size * 0.82, size), Vector3.new(x, y, z) + offset, cloudWhite:Lerp(Color3.fromRGB(225, 238, 255), rng:NextNumber(0, 0.18)), Enum.Material.SmoothPlastic)
            part.Shape = Enum.PartType.Ball
            part.CanCollide = false
            part.CanTouch = false
            part.CanQuery = false
            table.insert(puffs, part)
        end

        -- Slow drifting with a gentle vertical bob; each cluster keeps its shape.
        local drift = Vector3.new(rng:NextNumber(18, 32), rng:NextNumber(1.2, 2.8), rng:NextNumber(-7, 7))
        local duration = rng:NextNumber(42, 68)
        for partIndex, part in ipairs(puffs) do
            local phase = (partIndex / #puffs) * math.pi
            local goal = {
                Position = part.Position + Vector3.new(drift.X, drift.Y * math.sin(phase), drift.Z)
            }
            local tween = TweenService:Create(part, TweenInfo.new(duration, Enum.EasingStyle.Sine, Enum.EasingDirection.InOut, -1, true), goal)
            tween:Play()
        end
    end
end

local function buildWorld()
    setupLighting()
    local old = workspace:FindFirstChild("GWR_World")
    if old then old:Destroy() end
    local world = Instance.new("Folder")
    world.Name = "GWR_World"
    world.Parent = workspace

    -- Prefer the sculpted Blender island mesh; retain a safe terrain pad until it is imported.
    local islandMesh = placeArtAsset("GWR_Island_Terrain", world, CFrame.new(0, 0, 0), 4.5, true)
    if not islandMesh then
        makePart(world, "MainIsland_Fallback", Vector3.new(190, 4, 150), Vector3.new(0, -2, 0), Color3.fromRGB(80, 190, 105), Enum.Material.Grass)
    end
    makePart(world, "Path", Vector3.new(22, 0.3, 145), Vector3.new(0, 0.15, 0), Color3.fromRGB(245, 205, 135), Enum.Material.Sand)
    makePart(world, "PathEdgeLeft", Vector3.new(1.1, 0.18, 140), Vector3.new(-11.8, 0.38, 0), Color3.fromRGB(255, 226, 160), Enum.Material.Sand)
    makePart(world, "PathEdgeRight", Vector3.new(1.1, 0.18, 140), Vector3.new(11.8, 0.38, 0), Color3.fromRGB(255, 226, 160), Enum.Material.Sand)
    addAuthoredNature(world, Vector3.new(0, 0, 0), 88, 2417)
    createCloudLayer(world)
    for i = 1, 10 do
        local z = -62 + i * 13
        for _, side in ipairs({-1, 1}) do
            local stone = makePart(world, "PathSteppingStone_" .. i .. "_" .. side, Vector3.new(3.2, 0.35, 4.2), Vector3.new(side * 14, 0.45, z), Color3.fromRGB(225, 205, 170), Enum.Material.Slate)
            stone.CFrame *= CFrame.Angles(0, math.rad((i % 3 - 1) * 8), 0)
        end
    end

    plotsFolder = Instance.new("Folder")
    plotsFolder.Name = "Garages"
    plotsFolder.Parent = world

    for plotIndex = 1, Config.PLOT_COUNT do
        local plot = Instance.new("Model")
        plot.Name = "Garage_" .. plotIndex
        plot.Parent = plotsFolder
        local x = ((plotIndex - 1) % 3 - 1) * 58
        local z = (math.floor((plotIndex - 1) / 3) - 0.5) * 62

        -- Authored Blender garage mesh. Only the flat gameplay floor remains a simple Part.
        makePart(plot, "PlotFloor", Vector3.new(42, 1, 34), Vector3.new(x, 0.5, z), Color3.fromRGB(215, 225, 235), Enum.Material.Concrete)
        local garageModel = placeArtAsset("GWR_Garage_Studio", plot,
            CFrame.new(x, 1.0, z) * CFrame.Angles(0, math.rad(180), 0), 3.45, true)
        if garageModel then garageModel.Name = "GarageMesh" end

        local boxes = {}
        for boxIndex = 1, Config.BOXES_PER_PLOT do
            local col = (boxIndex - 1) % 3
            local row = math.floor((boxIndex - 1) / 3)
            local bx = x + (col - 1) * 11
            local bz = z - 7 + row * 12

            -- Invisible interaction anchor + imported Blender planter mesh (no visible Part-built box).
            local box = makePart(plot, "SoilBox_" .. boxIndex, Vector3.new(4.4, 1.2, 3.6), Vector3.new(bx, 1.25, bz), Color3.fromRGB(75, 48, 30), Enum.Material.Ground)
            box.Transparency = 1
            box.CanCollide = false
            box.CanTouch = false
            box.CanQuery = true
            placeArtAsset("GWR_Planter_Box", plot, CFrame.new(bx, 1.0, bz), 0.82, true)
            table.insert(boxes, box)
        end
        plot:SetAttribute("PlotIndex", plotIndex)
        plot:SetAttribute("OwnerUserId", 0)
        plot:SetAttribute("CenterX", x)
        plot:SetAttribute("CenterZ", z)
        plot:SetAttribute("BoxCount", #boxes)
        plot:SetAttribute("Available", true)
        plot:SetAttribute("InternalBoxesReady", true)
        plot:SetAttribute("OwnerName", "Available")
        plot:SetAttribute("PlotPosition", Vector3.new(x, 0, z))
        plot:SetAttribute("BoxPositions", #boxes)
        plot:SetAttribute("Assigned", false)
        plot:SetAttribute("GarageLabel", "GROW GARAGE " .. plotIndex)
        plot:SetAttribute("Reserved", false)
        plot:SetAttribute("Owner", "")
        plot:SetAttribute("PlotNumber", plotIndex)
        plot:SetAttribute("SpawnX", x)
        plot:SetAttribute("SpawnZ", z + 12)
        plot:SetAttribute("Created", true)
        plot:SetAttribute("Style", "Bright")
        plot:SetAttribute("PlotReady", true)
        plot:SetAttribute("Boxes", #boxes)
        plot:SetAttribute("PlantLimit", Config.BOXES_PER_PLOT)
        plot:SetAttribute("MutationSlots", 7)
        plot:SetAttribute("GarageType", "Starter")
        plot:SetAttribute("DataVersion", 1)
        plot:SetAttribute("WeatherReactive", true)
        plot:SetAttribute("VisualTheme", "Colorful")
        plot:SetAttribute("OwnerUserId", 0)
        plot:SetAttribute("IsOccupied", false)
        plot:SetAttribute("PlotId", plotIndex)
        plot:SetAttribute("BuildVersion", "0.1.0")
        plot:SetAttribute("CanExpand", false)
        plot:SetAttribute("PlantCount", 0)
        plot:SetAttribute("WorldPosition", Vector3.new(x, 0, z))
        plot:SetAttribute("Zone", "Starter")
        plot:SetAttribute("IsGarage", true)
        plot:SetAttribute("Nameplate", "GROW GARAGE " .. plotIndex)
        plot:SetAttribute("AssignedUserId", 0)
        plot:SetAttribute("PlotStatus", "Open")
        plot:SetAttribute("PlotOwner", "None")
        plot:SetAttribute("Weather", currentWeather)
        plot:SetAttribute("LastUpdated", os.time())
        plot:SetAttribute("PlotCapacity", Config.BOXES_PER_PLOT)
        plot:SetAttribute("StarterPlot", true)
        plot:SetAttribute("GarageIndex", plotIndex)
        plot:SetAttribute("Active", true)
        plot:SetAttribute("PlotVersion", 1)
        plot:SetAttribute("SeedType", "Starter")
        plot:SetAttribute("HasGarage", true)
        plot:SetAttribute("IsStarter", true)
        plot:SetAttribute("ReservedFor", 0)
        plot:SetAttribute("AssignedTo", 0)
        plot:SetAttribute("PlayerName", "")
        plot:SetAttribute("CanPlant", true)
        plot:SetAttribute("CanHarvest", true)
        plot:SetAttribute("CanTrade", false)
        plot:SetAttribute("CanVisit", true)
        plot:SetAttribute("PlotInitialized", true)
        plot:SetAttribute("BoxLayout", "3x2")
        plot:SetAttribute("ThemeColor", "Blue")
        plot:SetAttribute("LastOwner", "")
        plot:SetAttribute("Occupied", false)
        plot:SetAttribute("PlotName", "Garage " .. plotIndex)
        plot:SetAttribute("IsPublic", false)
        plot:SetAttribute("OwnerDisplayName", "Unclaimed")
        plot:SetAttribute("MaxPlants", Config.BOXES_PER_PLOT)
        plot:SetAttribute("PlotLocked", false)
        plot:SetAttribute("WorldSlot", plotIndex)
        plot:SetAttribute("IsClaimed", false)
        plot:SetAttribute("SpawnReady", true)
        plot:SetAttribute("Ready", true)
        plot:SetAttribute("LayoutVersion", 1)
        plot:SetAttribute("BoxCountActual", #boxes)
        plot:SetAttribute("CreatedAt", os.time())
        plot:SetAttribute("PlotColor", Color3.fromRGB(95, 155, 225))
        plot:SetAttribute("GarageColor", Color3.fromRGB(95, 155, 225))
        plot:SetAttribute("DoorOpen", true)
        plot:SetAttribute("HasRoof", true)
        plot:SetAttribute("HasWalls", true)
        plot:SetAttribute("Prototype", true)
        plot:SetAttribute("OwnerUserId", 0)

        playerPlots[plotIndex] = { model = plot, boxes = boxes, owner = nil, data = {} }
    end
end

local function loadData(player)
    local data = { coins = Config.STARTING_COINS, seeds = Config.STARTING_SEEDS }
    local ok, saved = pcall(function() return Store:GetAsync("u_" .. player.UserId) end)
    if ok and type(saved) == "table" then
        data.coins = tonumber(saved.coins) or data.coins
        data.seeds = tonumber(saved.seeds) or data.seeds
    end
    playerData[player] = data
    return data
end

local function saveData(player)
    local data = playerData[player]
    if not data then return end
    pcall(function()
        Store:SetAsync("u_" .. player.UserId, { coins = data.coins, seeds = data.seeds })
    end)
end

local function assignPlot(player)
    for _, plot in ipairs(playerPlots) do
        if not plot.owner then
            plot.owner = player
            plot.model:SetAttribute("OwnerUserId", player.UserId)
            plot.model:SetAttribute("OwnerName", player.DisplayName)
            plot.model:SetAttribute("IsOccupied", true)
            plot.model:SetAttribute("PlotStatus", "Claimed")
            for _, box in ipairs(plot.boxes) do
                local boxData = { owner = player, plantedAt = nil }
                plot.data[box] = boxData
                updateBoxPrompt(box, boxData)
            end
            return plot
        end
    end
end

local function sendState(player)
    local data = playerData[player]
    if data then StateUpdate:FireClient(player, data.coins, data.seeds, currentWeather) end
end

BuySeeds.OnServerEvent:Connect(function(player)
    local data = playerData[player]
    if not data then return end
    if data.coins < Config.SEED_PACK_PRICE then
        Toast:FireClient(player, "Not enough coins.")
        return
    end
    data.coins -= Config.SEED_PACK_PRICE
    data.seeds += Config.SEED_PACK_AMOUNT
    Toast:FireClient(player, "Bought 3 seeds!")
    sendState(player)
end)

Players.PlayerAdded:Connect(function(player)
    local data = loadData(player)
    local plot = assignPlot(player)
    if not plot then
        Toast:FireClient(player, "All starter garages are occupied.")
    elseif player.Character then
        player.Character:PivotTo(CFrame.new(plot.model:GetAttribute("CenterX"), 5, plot.model:GetAttribute("CenterZ") + 12))
    end
    player.CharacterAdded:Connect(function(character)
        if plot then
            character:PivotTo(CFrame.new(plot.model:GetAttribute("CenterX"), 5, plot.model:GetAttribute("CenterZ") + 12))
        end
    end)
    sendState(player)
end)

Players.PlayerRemoving:Connect(function(player)
    saveData(player)
    local plot = playerPlots
    for _, item in ipairs(plot) do
        if item.owner == player then
            item.owner = nil
            item.model:SetAttribute("OwnerUserId", 0)
            item.model:SetAttribute("OwnerName", "Available")
            item.model:SetAttribute("IsOccupied", false)
            item.model:SetAttribute("PlotStatus", "Open")
            for _, box in ipairs(item.boxes) do
                local prompt = box:FindFirstChildOfClass("ProximityPrompt")
                if prompt then prompt:Destroy() end
                local visual = box:FindFirstChild("PlantVisual")
                if visual then visual:Destroy() end
                item.data[box] = nil
            end
        end
    end
    playerData[player] = nil
end)

task.spawn(function()
    while true do
        task.wait(60)
        for player in pairs(playerData) do saveData(player) end
    end
end)

task.spawn(function()
    local index = 1
    while true do
        local weather = Config.Weather[index]
        currentWeather = weather.Name
        Lighting.ColorCorrectionEffect.TintColor = weather.Color:Lerp(Color3.new(1, 1, 1), 0.45)
        for player in pairs(playerData) do
            Toast:FireClient(player, "Weather changed: " .. weather.Name)
            sendState(player)
        end
        index = index % #Config.Weather + 1
        task.wait(Config.WEATHER_DURATION)
    end
end)

buildWorld()
