package com.twoi.combatdoll.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Inert old-save identity only: no ticker, work manager, UI, creative tab or recipe. */
public final class LegacyPistonWorkArea {
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,"piston");
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,"piston");
    private static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"piston");
    public static final DeferredHolder<Block,RetiredBlock> BLOCK=BLOCKS.register("work_area",()->new RetiredBlock(BlockBehaviour.Properties.of().strength(2)));
    public static final DeferredHolder<Item,BlockItem> ITEM=ITEMS.register("work_area",()->new BlockItem(BLOCK.get(),new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<RetiredEntity>> TYPE=TYPES.register("work_area",()->BlockEntityType.Builder.of(RetiredEntity::new,BLOCK.get()).build(null));
    private LegacyPistonWorkArea(){ }
    public static void register(IEventBus bus){
        if(!net.neoforged.fml.ModList.get().isLoaded("huoshai")){
            var old=ResourceLocation.parse("huoshai:work_area");var current=ResourceLocation.parse("piston:work_area");
            BLOCKS.addAlias(old,current);ITEMS.addAlias(old,current);TYPES.addAlias(old,current);
        }
        BLOCKS.register(bus);ITEMS.register(bus);TYPES.register(bus);
    }
    public static final class RetiredBlock extends Block implements EntityBlock {
        RetiredBlock(BlockBehaviour.Properties properties){super(properties);}
        @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new RetiredEntity(pos,state);}
    }
    public static final class RetiredEntity extends BlockEntity {
        private CompoundTag legacy=new CompoundTag();
        RetiredEntity(BlockPos pos,BlockState state){super(TYPE.get(),pos,state);}
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries){
            super.loadAdditional(tag,registries);legacy=tag.copy();
            legacy.remove("id");legacy.remove("x");legacy.remove("y");legacy.remove("z");
        }
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries){
            super.saveAdditional(tag,registries);tag.merge(legacy);
        }
    }
}
